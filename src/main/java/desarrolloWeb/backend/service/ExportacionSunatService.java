package desarrolloWeb.backend.service;

import desarrolloWeb.backend.config.FacturacionProperties;
import desarrolloWeb.backend.config.ParametrosPlanilla;
import desarrolloWeb.backend.entity.Compra;
import desarrolloWeb.backend.entity.EstadoPlanilla;
import desarrolloWeb.backend.entity.EstadoVenta;
import desarrolloWeb.backend.entity.MovimientoStock;
import desarrolloWeb.backend.entity.Nota;
import desarrolloWeb.backend.entity.PeriodoTributario;
import desarrolloWeb.backend.entity.Planilla;
import desarrolloWeb.backend.entity.PlanillaDetalle;
import desarrolloWeb.backend.entity.TipoComprobante;
import desarrolloWeb.backend.entity.TipoDocumento;
import desarrolloWeb.backend.entity.TipoNota;
import desarrolloWeb.backend.entity.Venta;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.CompraRepository;
import desarrolloWeb.backend.repository.MovimientoStockRepository;
import desarrolloWeb.backend.repository.NotaRepository;
import desarrolloWeb.backend.repository.PeriodoTributarioRepository;
import desarrolloWeb.backend.repository.PlanillaRepository;
import desarrolloWeb.backend.repository.VentaRepository;
import desarrolloWeb.backend.util.CalculadoraPlanilla;
import desarrolloWeb.backend.util.ValidadorRegistrosElectronicos;
import desarrolloWeb.backend.util.ValidadorRegistrosElectronicos.RegistroCompra;
import desarrolloWeb.backend.util.ValidadorRegistrosElectronicos.RegistroVenta;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/* Archivos para SUNAT generados con los datos del sistema:
   - PLE 5.x: Registro de Ventas e Ingresos (14.1) y Registro de Compras (8.1), TXT separado por "|"
   - PLAME (PDT 601): remuneraciones (.rem), jornada (.jor) y días no laborados (.snl) de una planilla aprobada
   Son la estructura de importación de SUNAT: antes de presentar se validan con el PVS del PLE / el PDT PLAME
   (los códigos de las tablas paramétricas se revisan ahí; ver CONCEPTOS_PLAME). */
@Service
public class ExportacionSunatService {

    public record Archivo(String nombre, String tipo, byte[] contenido) {
    }

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String SIN_FECHA = "01/01/0001";

    /* Tabla 22 del PLAME (conceptos remunerativos y descuentos) */
    static final String REMUNERACION_BASICA = "0121";
    static final String SOBRETIEMPO_25 = "0105";
    static final String SOBRETIEMPO_35 = "0106";
    static final String REMUNERACION_VACACIONAL = "0118";
    static final String ADELANTO = "0701";
    static final String RETENCION_JUDICIAL = "0703";
    static final String TARDANZAS = "0704";
    static final String INASISTENCIAS = "0705";
    static final String COMISION_AFP = "0601";
    static final String RENTA_QUINTA = "0605";
    static final String PRIMA_SEGURO_AFP = "0606";
    static final String ONP = "0607";
    static final String APORTE_AFP = "0608";
    static final String ESSALUD = "0804";
    /* Tabla 21 (suspensión de la relación laboral) */
    static final String SNL_PERMISO_SIN_GOCE = "05";
    static final String SNL_FALTA_INJUSTIFICADA = "07";

    private final VentaRepository ventaRepository;
    private final NotaRepository notaRepository;
    private final CompraRepository compraRepository;
    private final PlanillaRepository planillaRepository;
    private final MovimientoStockRepository movimientoStockRepository;
    private final PeriodoTributarioRepository periodoRepository;
    private final ParametroNormativoService parametroService;
    private final FacturacionProperties facturacion;
    private final ParametrosPlanilla parametros;
    private final ValidadorRegistrosElectronicos validador = new ValidadorRegistrosElectronicos();

    @Autowired
    public ExportacionSunatService(VentaRepository ventaRepository, NotaRepository notaRepository,
                                   CompraRepository compraRepository, PlanillaRepository planillaRepository,
                                   MovimientoStockRepository movimientoStockRepository,
                                   PeriodoTributarioRepository periodoRepository,
                                   ParametroNormativoService parametroService,
                                   FacturacionProperties facturacion, ParametrosPlanilla parametros) {
        this.ventaRepository = ventaRepository;
        this.notaRepository = notaRepository;
        this.compraRepository = compraRepository;
        this.planillaRepository = planillaRepository;
        this.movimientoStockRepository = movimientoStockRepository;
        this.periodoRepository = periodoRepository;
        this.parametroService = parametroService;
        this.facturacion = facturacion;
        this.parametros = parametros;
    }

    public ExportacionSunatService(VentaRepository ventaRepository, NotaRepository notaRepository,
                                   CompraRepository compraRepository, PlanillaRepository planillaRepository,
                                   FacturacionProperties facturacion, ParametrosPlanilla parametros) {
        this(ventaRepository, notaRepository, compraRepository, planillaRepository,
                null, null, null, facturacion, parametros);
    }

    // ---------- PLE 14.1 Registro de Ventas (solo periodos previos al SIRE o cuando esté habilitado) ----------

    @Transactional(readOnly = true)
    public Archivo registroVentas(int anio, int mes) {
        if (parametroService != null && parametroService.debeBloquearPleRvieRce(anio, mes)) {
            throw new ReglaNegocioException("El periodo " + anio + "-" + String.format("%02d", mes)
                    + " está obligado al SIRE (RVIE): exporta desde el módulo SIRE en lugar de PLE 14.1.");
        }
        YearMonth p = YearMonth.of(anio, mes);
        String periodo = String.format("%d%02d00", anio, mes);
        List<Venta> ventas = new ArrayList<>(ventaRepository.buscarConClientePorPeriodo(p.atDay(1), p.atEndOfMonth()));
        ventas.sort(Comparator.comparing(Venta::getFecha).thenComparing(Venta::getNumeroComprobante));
        List<Nota> notasPeriodo = notaRepository.listarConVenta().stream()
                .filter(nota -> YearMonth.from(nota.getFecha()).equals(p))
                .toList();
        validarVentasParaExportar(anio, mes, ventas, notasPeriodo);

        List<String> lineas = new ArrayList<>();
        int n = 0;
        for (Venta v : ventas) {
            n++;
            boolean anulada = v.getEstado() == EstadoVenta.ANULADA;
            String[] serieNumero = serieNumero(v.getNumeroComprobante());
            lineas.add(linea(periodo, "V" + v.getId(), "M" + n, fecha(v.getFecha()), SIN_FECHA,
                    v.getTipoComprobante() == TipoComprobante.FACTURA ? "01" : "03", serieNumero[0], serieNumero[1], "",
                    tipoDoc(v.getCliente().getTipoDocumento()), v.getCliente().getDocumento(), recortar(v.getCliente().getNombre(), 100),
                    "0.00", monto(anulada ? null : v.getMontoSinIgv()), "0.00", monto(anulada ? null : v.getIgv()), "0.00",
                    "0.00", "0.00", "0.00", "0.00", "0.00", "0.00", "0.00", monto(anulada ? null : v.getMontoTotal()),
                    "PEN", "1.000", SIN_FECHA, "00", "-", "-", "", "", "", anulada ? "2" : "1"));
        }
        for (Nota nota : notasPeriodo) {
            n++;
            Venta v = nota.getVenta();
            boolean credito = nota.getTipo() == TipoNota.CREDITO;
            String signo = credito ? "-" : "";
            String[] sn = serieNumero(nota.getNumero());
            String[] ref = serieNumero(v.getNumeroComprobante());
            lineas.add(linea(periodo, "N" + nota.getId(), "M" + n, fecha(nota.getFecha()), SIN_FECHA, credito ? "07" : "08",
                    sn[0], sn[1], "", tipoDoc(v.getCliente().getTipoDocumento()), v.getCliente().getDocumento(),
                    recortar(v.getCliente().getNombre(), 100), "0.00", signo + monto(nota.getMontoSinIgv()), "0.00",
                    signo + monto(nota.getIgv()), "0.00", "0.00", "0.00", "0.00", "0.00", "0.00", "0.00", "0.00",
                    signo + monto(nota.getMontoTotal()), "PEN", "1.000", fecha(v.getFecha()),
                    v.getTipoComprobante() == TipoComprobante.FACTURA ? "01" : "03", ref[0], ref[1], "", "", "", "1"));
        }
        return new Archivo(nombrePle(anio, mes, "140100", !lineas.isEmpty()), "text/plain", texto(lineas));
    }

    // ---------- PLE 8.1 Registro de Compras (solo periodos previos al SIRE o cuando esté habilitado) ----------

    @Transactional(readOnly = true)
    public Archivo registroCompras(int anio, int mes) {
        if (parametroService != null && parametroService.debeBloquearPleRvieRce(anio, mes)) {
            throw new ReglaNegocioException("El periodo " + anio + "-" + String.format("%02d", mes)
                    + " está obligado al SIRE (RCE): exporta desde el módulo SIRE en lugar de PLE 8.1.");
        }
        YearMonth p = YearMonth.of(anio, mes);
        String periodo = String.format("%d%02d00", anio, mes);
        List<Compra> compras = new ArrayList<>(compraRepository.buscarConProveedorPorPeriodo(p.atDay(1), p.atEndOfMonth()));
        compras.sort(Comparator.comparing(Compra::getFecha).thenComparing(Compra::getId));
        validarComprasParaExportar(anio, mes, compras);

        List<String> lineas = new ArrayList<>();
        int n = 0;
        for (Compra c : compras) {
            n++;
            String[] sn = serieNumero(c.getNumeroComprobante());
            lineas.add(linea(periodo, "C" + c.getId(), "M" + n, fecha(c.getFecha()), SIN_FECHA, "01", sn[0], "0", sn[1], "",
                    "6", c.getProveedor().getRuc(), recortar(c.getProveedor().getRazonSocial(), 100),
                    monto(c.getMontoSinIgv()), monto(c.getIgv()), "0.00", "0.00", "0.00", "0.00", "0.00", "0.00", "0.00", "0.00",
                    monto(c.getMontoTotal()), "PEN", "1.000", SIN_FECHA, "00", "-", "", "-", SIN_FECHA, "0", "", "1", "",
                    "", "", "", "", "", "1"));
        }
        return new Archivo(nombrePle(anio, mes, "080100", !lineas.isEmpty()), "text/plain", texto(lineas));
    }

    // ---------- PLE 12.1 Registro de Inventario Permanente en Unidades Físicas (Kárdex) ----------

    @Transactional(readOnly = true)
    public Archivo registroKardex(int anio, int mes) {
        YearMonth p = YearMonth.of(anio, mes);
        if (parametroService != null
                && !parametroService.obtenerBooleano(ParametroNormativoService.PLE_KARDEX_OBLIGATORIO, p.atEndOfMonth(), true)) {
            throw new ReglaNegocioException("La exportación PLE de Kárdex (12.1) está deshabilitada por parámetro normativo.");
        }
        if (esPeriodoCerrado(anio, mes)) {
            throw new ReglaNegocioException("El periodo " + anio + "-" + String.format("%02d", mes) + " está CERRADO.");
        }
        String periodo = String.format("%d%02d00", anio, mes);
        List<MovimientoStock> movimientos = movimientoStockRepository == null ? List.of()
                : movimientoStockRepository.buscarPorPeriodo(p.atDay(1).atStartOfDay(), p.plusMonths(1).atDay(1).atStartOfDay());
        List<String> lineas = new ArrayList<>();
        int n = 0;
        for (MovimientoStock m : movimientos) {
            n++;
            String[] sn = serieNumero(m.getReferencia() == null ? "" : m.getReferencia());
            String codAlmacen = m.getAlmacen() != null ? recortar(m.getAlmacen().getCodigo(), 4) : "0000";
            String entrada = m.getTipo() == MovimientoStock.Tipo.ENTRADA ? cantidad(m.getCantidad()) : "0.000";
            String salida = m.getTipo() == MovimientoStock.Tipo.SALIDA ? cantidad(m.getCantidad()) : "0.000";
            lineas.add(linea(periodo, "K" + m.getId(), "M" + n, codAlmacen, "9", "01",
                    recortar(m.getProducto().getCodigo(), 24), "", fecha(m.getFecha().toLocalDate()),
                    tipoDocKardex(m), sn[0], sn[1], tipoOperacionKardex(m.getMotivo()),
                    recortar(m.getProducto().getDescripcion(), 80), m.getProducto().getUnidad(),
                    entrada, salida, "1"));
        }
        return new Archivo(nombrePle(anio, mes, "120100", !lineas.isEmpty()), "text/plain", texto(lineas));
    }

    // ---------- PLAME ----------

    /* ZIP con .rem, .jor y .snl de la planilla aprobada, listos para "Importar" en el PDT PLAME */
    @Transactional(readOnly = true)
    public Archivo plame(Long planillaId) {
        Planilla planilla = planillaRepository.findById(planillaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la planilla " + planillaId));
        if (planilla.getEstado() != EstadoPlanilla.APROBADA) {
            throw new ReglaNegocioException("Solo se exporta al PLAME una planilla aprobada por Contabilidad");
        }
        CalculadoraPlanilla.Parametros par = parametros.vigentes(
                java.time.YearMonth.of(planilla.getAnio(), planilla.getMes()).atEndOfMonth());
        List<String> rem = new ArrayList<>();
        List<String> jor = new ArrayList<>();
        List<String> snl = new ArrayList<>();
        for (PlanillaDetalle d : planilla.getDetalles()) {
            String tipoDoc = d.getDocumentoIdentidad().length() == 8 ? "01" : "04";
            String doc = d.getDocumentoIdentidad();
            BigDecimal basica = d.getRemuneracionBruta().add(d.getDescuentoInasistencias()).add(d.getDescuentoTardanzas())
                    .subtract(d.getSobretiempo25()).subtract(d.getSobretiempo35()).subtract(d.getCompensacionVacacional());
            rem.add(linea(tipoDoc, doc, REMUNERACION_BASICA, monto(basica), monto(basica)));
            if (d.getSobretiempo25().signum() > 0) {
                rem.add(linea(tipoDoc, doc, SOBRETIEMPO_25, monto(d.getSobretiempo25()), monto(d.getSobretiempo25())));
            }
            if (d.getSobretiempo35().signum() > 0) {
                rem.add(linea(tipoDoc, doc, SOBRETIEMPO_35, monto(d.getSobretiempo35()), monto(d.getSobretiempo35())));
            }
            if (d.getCompensacionVacacional().signum() > 0) {
                rem.add(linea(tipoDoc, doc, REMUNERACION_VACACIONAL, monto(d.getCompensacionVacacional()), monto(d.getCompensacionVacacional())));
            }
            if (d.getDescuentoAdelantos().signum() > 0) {
                rem.add(linea(tipoDoc, doc, ADELANTO, monto(d.getDescuentoAdelantos()), monto(d.getDescuentoAdelantos())));
            }
            if (d.getRetencionJudicial().signum() > 0) {
                rem.add(linea(tipoDoc, doc, RETENCION_JUDICIAL, monto(d.getRetencionJudicial()), monto(d.getRetencionJudicial())));
            }
            if (d.getDescuentoTardanzas().signum() > 0) {
                rem.add(linea(tipoDoc, doc, TARDANZAS, monto(d.getDescuentoTardanzas()), monto(d.getDescuentoTardanzas())));
            }
            if (d.getDescuentoInasistencias().signum() > 0) {
                rem.add(linea(tipoDoc, doc, INASISTENCIAS, monto(d.getDescuentoInasistencias()), monto(d.getDescuentoInasistencias())));
            }
            if ("ONP".equals(d.getSistemaPension())) {
                rem.add(linea(tipoDoc, doc, ONP, monto(d.getDescuentoPension()), monto(d.getDescuentoPension())));
            } else {
                // Se separa el descuento AFP en aporte, prima de seguro y comisión (la comisión cierra la suma)
                BigDecimal bruto = d.getRemuneracionBruta();
                BigDecimal aporte = bruto.multiply(par.aporteAfp()).setScale(2, RoundingMode.HALF_UP);
                BigDecimal prima = bruto.min(par.rma()).multiply(par.primaAfp()).setScale(2, RoundingMode.HALF_UP);
                BigDecimal comision = d.getDescuentoPension().subtract(aporte).subtract(prima).max(BigDecimal.ZERO);
                rem.add(linea(tipoDoc, doc, APORTE_AFP, monto(aporte), monto(aporte)));
                rem.add(linea(tipoDoc, doc, PRIMA_SEGURO_AFP, monto(prima), monto(prima)));
                rem.add(linea(tipoDoc, doc, COMISION_AFP, monto(comision), monto(comision)));
            }
            if (d.getRentaQuinta().signum() > 0) {
                rem.add(linea(tipoDoc, doc, RENTA_QUINTA, monto(d.getRentaQuinta()), monto(d.getRentaQuinta())));
            }
            rem.add(linea(tipoDoc, doc, ESSALUD, monto(d.getEssalud()), monto(d.getEssalud())));

            int diasNoLaborados = Math.min(d.getDiasLaborados(), d.getFaltas() + d.getDiasSinGoce());
            int diasTrabajados = d.getDiasLaborados() - diasNoLaborados;
            jor.add(linea(tipoDoc, doc, String.valueOf(diasTrabajados * CalculadoraPlanilla.HORAS_JORNADA), "0", "0", "0"));
            if (d.getFaltas() > 0) snl.add(linea(tipoDoc, doc, SNL_FALTA_INJUSTIFICADA, String.valueOf(d.getFaltas())));
            if (d.getDiasSinGoce() > 0) snl.add(linea(tipoDoc, doc, SNL_PERMISO_SIN_GOCE, String.valueOf(d.getDiasSinGoce())));
        }
        String base = String.format("0601%d%02d%s", planilla.getAnio(), planilla.getMes(), ruc());
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(salida)) {
            agregar(zip, base + ".rem", rem);
            agregar(zip, base + ".jor", jor);
            agregar(zip, base + ".snl", snl);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new Archivo(base + ".zip", "application/zip", salida.toByteArray());
    }

    // ---------- Internos ----------

    private String ruc() {
        return facturacion.emisor() == null || facturacion.emisor().ruc() == null ? "00000000000" : facturacion.emisor().ruc();
    }

    /* LE + RUC + AAAA + MM + 00 + libro + 00 + operación 1 + contenido (1 con datos, 0 vacío) + moneda 1 (soles) + 1 */
    private String nombrePle(int anio, int mes, String libro, boolean conDatos) {
        return String.format("LE%s%d%02d00%s001%d11.txt", ruc(), anio, mes, libro, conDatos ? 1 : 0);
    }

    private static void agregar(ZipOutputStream zip, String nombre, List<String> lineas) throws IOException {
        zip.putNextEntry(new ZipEntry(nombre));
        zip.write(texto(lineas));
        zip.closeEntry();
    }

    /* Cada campo seguido de "|" (formato de importación de SUNAT) */
    private static String linea(String... campos) {
        StringBuilder sb = new StringBuilder();
        for (String c : campos) {
            sb.append(c == null ? "" : c.replace("|", " ")).append('|');
        }
        return sb.toString();
    }

    private static byte[] texto(List<String> lineas) {
        return String.join("\r\n", lineas).concat(lineas.isEmpty() ? "" : "\r\n").getBytes(StandardCharsets.ISO_8859_1);
    }

    private static String[] serieNumero(String comprobante) {
        int guion = comprobante.indexOf('-');
        return guion < 0 ? new String[]{"", comprobante} : new String[]{comprobante.substring(0, guion), comprobante.substring(guion + 1)};
    }

    private static String tipoDoc(TipoDocumento t) {
        return t == TipoDocumento.RUC ? "6" : "1";
    }

    private static String fecha(LocalDate f) {
        return f.format(FECHA);
    }

    private static String monto(BigDecimal m) {
        return (m == null ? BigDecimal.ZERO : m).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String cantidad(BigDecimal c) {
        return (c == null ? BigDecimal.ZERO : c).setScale(3, RoundingMode.HALF_UP).toPlainString();
    }

    private boolean esPeriodoCerrado(int anio, int mes) {
        return periodoRepository != null && periodoRepository.findByAnioAndMes(anio, mes)
                .map(p -> p.getEstado() == PeriodoTributario.Estado.CERRADO)
                .orElse(false);
    }

    private void validarVentasParaExportar(int anio, int mes, List<Venta> ventas, List<Nota> notas) {
        List<RegistroVenta> registros = new ArrayList<>();
        for (Venta v : ventas) {
            registros.add(new RegistroVenta(v.getId(), "VENTA",
                    v.getTipoComprobante() == TipoComprobante.FACTURA ? "01" : "03",
                    v.getNumeroComprobante(), v.getFecha(), v.getCliente().getDocumento(),
                    v.getEstado() == EstadoVenta.ANULADA, v.getSunat().getEstado(), v.getBaja().getEstado(),
                    v.getMontoSinIgv(), v.getIgv(), v.getMontoTotal()));
        }
        for (Nota n : notas) {
            registros.add(new RegistroVenta(n.getId(), "NOTA",
                    n.getTipo() == TipoNota.CREDITO ? "07" : "08",
                    n.getNumero(), n.getFecha(), n.getVenta().getCliente().getDocumento(),
                    false, n.getSunat().getEstado(), null,
                    n.getMontoSinIgv(), n.getIgv(), n.getMontoTotal()));
        }
        var res = validador.validarVentas(registros, esPeriodoCerrado(anio, mes));
        if (!res.valido()) {
            throw new ReglaNegocioException("Validación PLE Ventas fallida: " + res.errores().getFirst().mensaje());
        }
    }

    private void validarComprasParaExportar(int anio, int mes, List<Compra> compras) {
        List<RegistroCompra> registros = compras.stream()
                .map(c -> new RegistroCompra(c.getId(), c.getNumeroComprobante(), c.getFecha(),
                        c.getProveedor().getRuc(), c.getProveedor().getRazonSocial(),
                        c.getMontoSinIgv(), c.getIgv(), c.getMontoTotal()))
                .toList();
        var res = validador.validarCompras(registros, esPeriodoCerrado(anio, mes));
        if (!res.valido()) {
            throw new ReglaNegocioException("Validación PLE Compras fallida: " + res.errores().getFirst().mensaje());
        }
    }

    private static String tipoDocKardex(MovimientoStock m) {
        if (m.getVenta() != null) {
            return m.getVenta().getTipoComprobante() == TipoComprobante.FACTURA ? "01" : "03";
        }
        return m.getCompra() != null ? "01" : "00";
    }

    private static String tipoOperacionKardex(MovimientoStock.Motivo motivo) {
        return switch (motivo) {
            case VENTA -> "01";
            case COMPRA -> "02";
            case DEVOLUCION_CLIENTE, ANULACION_VENTA -> "05";
            case DEVOLUCION_PROVEEDOR -> "06";
            case TRASLADO_ENTRADA, TRASLADO_SALIDA -> "11";
            case MERMA -> "13";
            case SALDO_INICIAL -> "16";
            default -> "99";
        };
    }

    private static String recortar(String t, int max) {
        return t == null ? "" : t.length() <= max ? t : t.substring(0, max);
    }
}
