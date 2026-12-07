package desarrolloWeb.backend.service;

import desarrolloWeb.backend.config.FacturacionProperties;
import desarrolloWeb.backend.dto.SireDtos.ConciliarPropuestaRequest;
import desarrolloWeb.backend.dto.SireDtos.ImportarPropuestaRequest;
import desarrolloWeb.backend.dto.SireDtos.PeriodoTributarioResponse;
import desarrolloWeb.backend.dto.SireDtos.ProblemaDto;
import desarrolloWeb.backend.dto.SireDtos.SirePropuestaItemResponse;
import desarrolloWeb.backend.dto.SireDtos.SirePropuestaResponse;
import desarrolloWeb.backend.dto.SireDtos.ValidacionPeriodoResponse;
import desarrolloWeb.backend.entity.Compra;
import desarrolloWeb.backend.entity.EstadoSunat;
import desarrolloWeb.backend.entity.EstadoVenta;
import desarrolloWeb.backend.entity.Nota;
import desarrolloWeb.backend.entity.PeriodoTributario;
import desarrolloWeb.backend.entity.PeriodoTributario.Estado;
import desarrolloWeb.backend.entity.SirePropuesta;
import desarrolloWeb.backend.entity.SirePropuesta.Origen;
import desarrolloWeb.backend.entity.SirePropuesta.Registro;
import desarrolloWeb.backend.entity.SirePropuestaItem;
import desarrolloWeb.backend.entity.SirePropuestaItem.EstadoComprobante;
import desarrolloWeb.backend.entity.TipoComprobante;
import desarrolloWeb.backend.entity.TipoDocumento;
import desarrolloWeb.backend.entity.TipoNota;
import desarrolloWeb.backend.entity.Venta;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.CompraRepository;
import desarrolloWeb.backend.repository.NotaRepository;
import desarrolloWeb.backend.repository.PeriodoTributarioRepository;
import desarrolloWeb.backend.repository.SirePropuestaRepository;
import desarrolloWeb.backend.repository.VentaRepository;
import desarrolloWeb.backend.service.ExportacionSunatService.Archivo;
import desarrolloWeb.backend.util.ConciliadorSire;
import desarrolloWeb.backend.util.ConciliadorSire.LineaSire;
import desarrolloWeb.backend.util.ConciliadorSire.ResultadoCruceGlobal;
import desarrolloWeb.backend.util.ValidadorRegistrosElectronicos;
import desarrolloWeb.backend.util.ValidadorRegistrosElectronicos.Problema;
import desarrolloWeb.backend.util.ValidadorRegistrosElectronicos.RegistroCompra;
import desarrolloWeb.backend.util.ValidadorRegistrosElectronicos.RegistroVenta;
import desarrolloWeb.backend.util.ValidadorRegistrosElectronicos.Resultado;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/* Integración SIRE (RVIE 140400 y RCE 080400):
   - Validaciones previas a exportar (comprobantes sin aceptar, duplicados, RUC inválido, periodo cerrado)
   - Generación e importación de propuestas
   - Comparación con registros propios y reporte de diferencias
   - Exportación del archivo ZIP de reemplazo (oportunidad 02)
   - Marcado de periodos conciliados y cierre/reapertura de periodos tributarios */
@Service
public class SireService {

    private final VentaRepository ventaRepository;
    private final NotaRepository notaRepository;
    private final CompraRepository compraRepository;
    private final PeriodoTributarioRepository periodoRepository;
    private final SirePropuestaRepository propuestaRepository;
    private final ParametroNormativoService parametroService;
    private final FacturacionProperties facturacion;
    private final ValidadorRegistrosElectronicos validador = new ValidadorRegistrosElectronicos();
    private final Clock reloj;

    @Autowired
    public SireService(VentaRepository ventaRepository,
                       NotaRepository notaRepository,
                       CompraRepository compraRepository,
                       PeriodoTributarioRepository periodoRepository,
                       SirePropuestaRepository propuestaRepository,
                       ParametroNormativoService parametroService,
                       FacturacionProperties facturacion) {
        this(ventaRepository, notaRepository, compraRepository, periodoRepository,
                propuestaRepository, parametroService, facturacion, Clock.system(PortalService.ZONA));
    }

    SireService(VentaRepository ventaRepository,
                NotaRepository notaRepository,
                CompraRepository compraRepository,
                PeriodoTributarioRepository periodoRepository,
                SirePropuestaRepository propuestaRepository,
                ParametroNormativoService parametroService,
                FacturacionProperties facturacion,
                Clock reloj) {
        this.ventaRepository = ventaRepository;
        this.notaRepository = notaRepository;
        this.compraRepository = compraRepository;
        this.periodoRepository = periodoRepository;
        this.propuestaRepository = propuestaRepository;
        this.parametroService = parametroService;
        this.facturacion = facturacion;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public ValidacionPeriodoResponse validarPeriodo(int anio, int mes) {
        YearMonth ym = validarPeriodoMes(anio, mes);
        PeriodoTributario periodo = periodoRepository.findByAnioAndMes(anio, mes).orElse(null);
        boolean cerrado = periodo != null && periodo.getEstado() == Estado.CERRADO;

        Resultado resVentas = validador.validarVentas(cargarRegistrosVenta(ym), cerrado);
        Resultado resCompras = validador.validarCompras(cargarRegistrosCompra(ym), cerrado);

        List<ProblemaDto> errores = new ArrayList<>();
        resVentas.errores().forEach(p -> errores.add(toDto(p)));
        resCompras.errores().stream()
                .filter(p -> !"PERIODO_CERRADO".equals(p.codigo()))
                .forEach(p -> errores.add(toDto(p)));

        List<ProblemaDto> advertencias = new ArrayList<>();
        resVentas.advertencias().forEach(p -> advertencias.add(toDto(p)));
        resCompras.advertencias().forEach(p -> advertencias.add(toDto(p)));

        return new ValidacionPeriodoResponse(
                anio, mes,
                periodo == null ? Estado.ABIERTO : periodo.getEstado(),
                parametroService.esSireObligatorio(anio, mes),
                resVentas.valido(),
                resCompras.valido(),
                List.copyOf(errores),
                List.copyOf(advertencias));
    }

    @Transactional
    public SirePropuestaResponse generarPropuesta(int anio, int mes, Registro registro, String usuario) {
        YearMonth ym = validarPeriodoMes(anio, mes);
        verificarPeriodoAbierto(anio, mes);

        List<LineaSire> sistema = cargarLineasSistema(ym, registro, false);
        // La propuesta de SUNAT proviene de los comprobantes aceptados (CPE); en RCE usa los registros con RUC válido
        List<LineaSire> propuestaCpe = cargarLineasSistema(ym, registro, true);

        return guardarPropuesta(anio, mes, registro, Origen.SISTEMA, propuestaCpe, sistema, usuario);
    }

    @Transactional
    public SirePropuestaResponse importarYComparar(ImportarPropuestaRequest req, String usuario) {
        YearMonth ym = validarPeriodoMes(req.anio(), req.mes());
        verificarPeriodoAbierto(req.anio(), req.mes());

        List<LineaSire> propuestaImportada = ConciliadorSire.parsearPropuesta(req.contenido());
        List<LineaSire> sistema = cargarLineasSistema(ym, req.registro(), false);

        return guardarPropuesta(req.anio(), req.mes(), req.registro(), Origen.IMPORTADA, propuestaImportada, sistema, usuario);
    }

    @Transactional
    public SirePropuestaResponse conciliar(Long propuestaId, ConciliarPropuestaRequest req, String usuario) {
        SirePropuesta propuesta = propuestaRepository.buscarConItems(propuestaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la propuesta SIRE " + propuestaId));
        PeriodoTributario periodo = obtenerOCrearPeriodo(propuesta.getAnio(), propuesta.getMes());
        if (periodo.getEstado() == Estado.CERRADO) {
            throw new ReglaNegocioException("El periodo " + propuesta.getAnio() + "-"
                    + String.format("%02d", propuesta.getMes()) + " está CERRADO.");
        }
        boolean aceptarDif = req != null && req.aceptarDiferencias();
        String obs = req == null || req.observacion() == null || req.observacion().isBlank()
                ? null : req.observacion().trim();
        if (propuesta.getCantidadDiferencias() > 0 && !aceptarDif) {
            throw new ReglaNegocioException("La propuesta tiene " + propuesta.getCantidadDiferencias()
                    + " diferencias frente al sistema. Resuélvelas, descarga el reemplazo (02) o marca la aceptación con observación.");
        }
        if (aceptarDif && obs == null) {
            throw new IllegalArgumentException("Indica una observación para conciliar aceptando diferencias");
        }

        LocalDateTime ahora = LocalDateTime.now(reloj);
        propuesta.setEstado(SirePropuesta.Estado.CONCILIADA);
        propuesta.setConciliadaPor(usuario);
        propuesta.setConciliadaEn(ahora);

        if (propuesta.getRegistro() == Registro.RVIE) {
            periodo.setRvieConciliado(true);
            periodo.setRvieConciliadoEn(ahora);
            periodo.setRvieConciliadoPor(usuario);
        } else {
            periodo.setRceConciliado(true);
            periodo.setRceConciliadoEn(ahora);
            periodo.setRceConciliadoPor(usuario);
        }
        if (obs != null) {
            periodo.setObservacion(obs);
        }
        if (periodo.isRvieConciliado() && periodo.isRceConciliado()) {
            periodo.setEstado(Estado.CONCILIADO);
        }
        return toResponse(propuesta, true);
    }

    @Transactional(readOnly = true)
    public Archivo exportarReemplazoZip(int anio, int mes, Registro registro) {
        YearMonth ym = validarPeriodoMes(anio, mes);
        PeriodoTributario periodo = periodoRepository.findByAnioAndMes(anio, mes).orElse(null);
        boolean cerrado = periodo != null && periodo.getEstado() == Estado.CERRADO;
        if (registro == Registro.RVIE) {
            Resultado res = validador.validarVentas(cargarRegistrosVenta(ym), cerrado);
            if (!res.valido()) {
                throw new ReglaNegocioException("No se puede generar el reemplazo RVIE: "
                        + res.errores().getFirst().mensaje());
            }
        } else {
            Resultado res = validador.validarCompras(cargarRegistrosCompra(ym), cerrado);
            if (!res.valido()) {
                throw new ReglaNegocioException("No se puede generar el reemplazo RCE: "
                        + res.errores().getFirst().mensaje());
            }
        }

        List<LineaSire> lineas = cargarLineasSistema(ym, registro, false);
        String ruc = facturacion.emisor() == null || facturacion.emisor().ruc() == null
                ? "00000000000" : facturacion.emisor().ruc();
        String razon = facturacion.emisor() == null || facturacion.emisor().razonSocial() == null
                ? "EMPRESA" : facturacion.emisor().razonSocial();

        String nombreTxt = ConciliadorSire.nombreArchivoReemplazo(ruc, anio, mes, registro, !lineas.isEmpty());
        byte[] txt = ConciliadorSire.generarTxtReemplazo(ruc, razon, anio, mes, registro, lineas);
        String nombreZip = nombreTxt.replace(".txt", ".zip");

        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(salida)) {
            zip.putNextEntry(new ZipEntry(nombreTxt));
            zip.write(txt);
            zip.closeEntry();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new Archivo(nombreZip, "application/zip", salida.toByteArray());
    }

    @Transactional(readOnly = true)
    public List<SirePropuestaResponse> listarPropuestas(Integer anio, Integer mes) {
        List<SirePropuesta> lista = propuestaRepository.listarRecientes();
        return lista.stream()
                .filter(p -> anio == null || p.getAnio().equals(anio))
                .filter(p -> mes == null || p.getMes().equals(mes))
                .map(p -> toResponse(p, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public SirePropuestaResponse obtenerPropuesta(Long id) {
        SirePropuesta p = propuestaRepository.buscarConItems(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la propuesta SIRE " + id));
        return toResponse(p, true);
    }

    @Transactional(readOnly = true)
    public PeriodoTributarioResponse obtenerPeriodo(int anio, int mes) {
        validarPeriodoMes(anio, mes);
        PeriodoTributario p = periodoRepository.findByAnioAndMes(anio, mes).orElse(null);
        return toPeriodoResponse(anio, mes, p);
    }

    @Transactional(readOnly = true)
    public List<PeriodoTributarioResponse> listarPeriodos() {
        return periodoRepository.findAllByOrderByAnioDescMesDesc().stream()
                .map(p -> toPeriodoResponse(p.getAnio(), p.getMes(), p))
                .toList();
    }

    @Transactional
    public PeriodoTributarioResponse cerrarPeriodo(int anio, int mes, String observacion, String usuario) {
        validarPeriodoMes(anio, mes);
        ValidacionPeriodoResponse validacion = validarPeriodo(anio, mes);
        if (!validacion.errores().isEmpty()) {
            throw new ReglaNegocioException("No se puede cerrar el periodo con errores pendientes: "
                    + validacion.errores().getFirst().mensaje());
        }
        PeriodoTributario periodo = obtenerOCrearPeriodo(anio, mes);
        if (periodo.getEstado() == Estado.CERRADO) {
            throw new ReglaNegocioException("El periodo ya está cerrado");
        }
        if (parametroService.esSireObligatorio(anio, mes) && (!periodo.isRvieConciliado() || !periodo.isRceConciliado())) {
            throw new ReglaNegocioException("Antes de cerrar el periodo debes conciliar RVIE y RCE en el SIRE.");
        }
        periodo.setEstado(Estado.CERRADO);
        periodo.setCerradoEn(LocalDateTime.now(reloj));
        periodo.setCerradoPor(usuario);
        if (observacion != null && !observacion.isBlank()) {
            periodo.setObservacion(observacion.trim());
        }
        return toPeriodoResponse(anio, mes, periodo);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public PeriodoTributarioResponse reabrirPeriodo(int anio, int mes, String usuario) {
        validarPeriodoMes(anio, mes);
        PeriodoTributario periodo = periodoRepository.findByAnioAndMes(anio, mes)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No existe registro de cierre para el periodo " + anio + "-" + String.format("%02d", mes)));
        if (periodo.getEstado() != Estado.CERRADO) {
            throw new ReglaNegocioException("El periodo no está cerrado");
        }
        periodo.setEstado(periodo.isRvieConciliado() && periodo.isRceConciliado()
                ? Estado.CONCILIADO : Estado.ABIERTO);
        periodo.setCerradoEn(null);
        periodo.setCerradoPor(null);
        periodo.setObservacion("Reabierto por " + usuario);
        return toPeriodoResponse(anio, mes, periodo);
    }

    // ---- Internos ----

    private SirePropuestaResponse guardarPropuesta(int anio, int mes, Registro registro, Origen origen,
                                                   List<LineaSire> propuestaLineas, List<LineaSire> sistemaLineas,
                                                   String usuario) {
        ResultadoCruceGlobal cruce = ConciliadorSire.cruzar(registro, propuestaLineas, sistemaLineas);

        SirePropuesta p = new SirePropuesta();
        p.setAnio(anio);
        p.setMes(mes);
        p.setRegistro(registro);
        p.setOrigen(origen);
        p.setTicket("SIRE-" + registro.name() + "-" + anio + String.format("%02d", mes) + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        p.setEstado(SirePropuesta.Estado.COMPARADA);
        p.setTotalPropuesta(cruce.totalPropuesta());
        p.setTotalSistema(cruce.totalSistema());
        p.setCantidadPropuesta(cruce.cantidadPropuesta());
        p.setCantidadSistema(cruce.cantidadSistema());
        p.setCantidadDiferencias(cruce.diferencias());
        p.setGeneradaPor(usuario);
        p.setGeneradaEn(LocalDateTime.now(reloj));

        for (ConciliadorSire.ItemCruce item : cruce.items()) {
            SirePropuestaItem entidad = new SirePropuestaItem();
            LineaSire v = item.vista();
            entidad.setTipoComprobante(v.tipoComprobante());
            entidad.setSerie(v.serie());
            entidad.setNumero(v.numero());
            entidad.setFechaEmision(v.fechaEmision());
            entidad.setTipoDocContraparte(v.tipoDocContraparte());
            entidad.setDocumentoContraparte(v.documentoContraparte());
            entidad.setRazonSocial(recortar(v.razonSocial(), 150));
            entidad.setBaseImponible(v.baseImponible());
            entidad.setIgv(v.igv());
            entidad.setOtrosTributos(v.otrosTributos());
            entidad.setImporteTotal(v.importeTotal());
            entidad.setMoneda(v.moneda());
            entidad.setEstadoComprobante(v.estado());
            entidad.setResultadoCruce(item.resultado());
            entidad.setReferenciaSistemaTipo(item.refSistemaTipo());
            entidad.setReferenciaSistemaId(item.refSistemaId());
            entidad.setBaseSistema(item.baseSistema());
            entidad.setIgvSistema(item.igvSistema());
            entidad.setTotalSistema(item.totalSistema());
            entidad.setDetalleDiferencia(item.detalleDiferencia());
            p.agregarItem(entidad);
        }

        SirePropuesta guardada = propuestaRepository.save(p);
        return toResponse(guardada, true);
    }

    private List<RegistroVenta> cargarRegistrosVenta(YearMonth ym) {
        List<RegistroVenta> lista = new ArrayList<>();
        for (Venta v : ventaRepository.buscarConClientePorPeriodo(ym.atDay(1), ym.atEndOfMonth())) {
            lista.add(new RegistroVenta(
                    v.getId(), "VENTA",
                    v.getTipoComprobante() == TipoComprobante.FACTURA ? "01" : "03",
                    v.getNumeroComprobante(), v.getFecha(),
                    v.getCliente().getDocumento(),
                    v.getEstado() == EstadoVenta.ANULADA,
                    v.getSunat().getEstado(),
                    v.getBaja().getEstado(),
                    v.getMontoSinIgv(), v.getIgv(), v.getMontoTotal()));
        }
        for (Nota n : notaRepository.listarConVenta()) {
            if (!YearMonth.from(n.getFecha()).equals(ym)) {
                continue;
            }
            lista.add(new RegistroVenta(
                    n.getId(), "NOTA",
                    n.getTipo() == TipoNota.CREDITO ? "07" : "08",
                    n.getNumero(), n.getFecha(),
                    n.getVenta().getCliente().getDocumento(),
                    false,
                    n.getSunat().getEstado(),
                    null,
                    n.getMontoSinIgv(), n.getIgv(), n.getMontoTotal()));
        }
        return lista;
    }

    private List<RegistroCompra> cargarRegistrosCompra(YearMonth ym) {
        return compraRepository.buscarConProveedorPorPeriodo(ym.atDay(1), ym.atEndOfMonth()).stream()
                .map(c -> new RegistroCompra(
                        c.getId(), c.getNumeroComprobante(), c.getFecha(),
                        c.getProveedor().getRuc(), c.getProveedor().getRazonSocial(),
                        c.getMontoSinIgv(), c.getIgv(), c.getMontoTotal()))
                .toList();
    }

    private List<LineaSire> cargarLineasSistema(YearMonth ym, Registro registro, boolean soloCpeValidos) {
        List<LineaSire> lista = new ArrayList<>();
        if (registro == Registro.RVIE) {
            for (Venta v : ventaRepository.buscarConClientePorPeriodo(ym.atDay(1), ym.atEndOfMonth())) {
                if (soloCpeValidos && v.getSunat().getEstado() != EstadoSunat.ACEPTADO) {
                    continue;
                }
                String[] sn = serieNumero(v.getNumeroComprobante());
                lista.add(new LineaSire(
                        v.getTipoComprobante() == TipoComprobante.FACTURA ? "01" : "03",
                        sn[0], sn[1], v.getFecha(),
                        v.getCliente().getTipoDocumento() == TipoDocumento.RUC ? "6" : "1",
                        v.getCliente().getDocumento(), v.getCliente().getNombre(),
                        v.getMontoSinIgv(), v.getIgv(), java.math.BigDecimal.ZERO, v.getMontoTotal(),
                        "PEN",
                        v.getEstado() == EstadoVenta.ANULADA ? EstadoComprobante.ANULADO : EstadoComprobante.ACTIVO,
                        "VENTA", v.getId()));
            }
            for (Nota n : notaRepository.listarConVenta()) {
                if (!YearMonth.from(n.getFecha()).equals(ym)) {
                    continue;
                }
                if (soloCpeValidos && n.getSunat().getEstado() != EstadoSunat.ACEPTADO) {
                    continue;
                }
                String[] sn = serieNumero(n.getNumero());
                Venta v = n.getVenta();
                lista.add(new LineaSire(
                        n.getTipo() == TipoNota.CREDITO ? "07" : "08",
                        sn[0], sn[1], n.getFecha(),
                        v.getCliente().getTipoDocumento() == TipoDocumento.RUC ? "6" : "1",
                        v.getCliente().getDocumento(), v.getCliente().getNombre(),
                        n.getMontoSinIgv(), n.getIgv(), java.math.BigDecimal.ZERO, n.getMontoTotal(),
                        "PEN", EstadoComprobante.ACTIVO, "NOTA", n.getId()));
            }
        } else {
            for (Compra c : compraRepository.buscarConProveedorPorPeriodo(ym.atDay(1), ym.atEndOfMonth())) {
                String[] sn = serieNumero(c.getNumeroComprobante());
                lista.add(new LineaSire(
                        "01", sn[0], sn[1], c.getFecha(),
                        "6", c.getProveedor().getRuc(), c.getProveedor().getRazonSocial(),
                        c.getMontoSinIgv(), c.getIgv(), java.math.BigDecimal.ZERO, c.getMontoTotal(),
                        "PEN", EstadoComprobante.ACTIVO, "COMPRA", c.getId()));
            }
        }
        return lista;
    }

    private void verificarPeriodoAbierto(int anio, int mes) {
        periodoRepository.findByAnioAndMes(anio, mes).ifPresent(p -> {
            if (p.getEstado() == Estado.CERRADO) {
                throw new ReglaNegocioException("El periodo " + anio + "-" + String.format("%02d", mes)
                        + " está CERRADO.");
            }
        });
    }

    private PeriodoTributario obtenerOCrearPeriodo(int anio, int mes) {
        return periodoRepository.findByAnioAndMes(anio, mes).orElseGet(() -> {
            PeriodoTributario p = new PeriodoTributario();
            p.setAnio(anio);
            p.setMes(mes);
            p.setEstado(Estado.ABIERTO);
            return periodoRepository.save(p);
        });
    }

    private PeriodoTributarioResponse toPeriodoResponse(int anio, int mes, PeriodoTributario p) {
        boolean sireObligatorio = parametroService.esSireObligatorio(anio, mes);
        if (p == null) {
            return new PeriodoTributarioResponse(anio, mes, Estado.ABIERTO, sireObligatorio,
                    false, false, null, null, null, null, null, null, null);
        }
        return new PeriodoTributarioResponse(anio, mes, p.getEstado(), sireObligatorio,
                p.isRvieConciliado(), p.isRceConciliado(),
                p.getRvieConciliadoEn(), p.getRvieConciliadoPor(),
                p.getRceConciliadoEn(), p.getRceConciliadoPor(),
                p.getCerradoEn(), p.getCerradoPor(), p.getObservacion());
    }

    private SirePropuestaResponse toResponse(SirePropuesta p, boolean conItems) {
        List<SirePropuestaItemResponse> items = !conItems ? List.of() : p.getItems().stream()
                .map(i -> new SirePropuestaItemResponse(
                        i.getId(), i.getOrden(), i.getTipoComprobante(), i.getSerie(), i.getNumero(),
                        i.getFechaEmision(), i.getTipoDocContraparte(), i.getDocumentoContraparte(),
                        i.getRazonSocial(), i.getBaseImponible(), i.getIgv(), i.getImporteTotal(),
                        i.getMoneda(), i.getEstadoComprobante(), i.getResultadoCruce(),
                        i.getReferenciaSistemaTipo(), i.getReferenciaSistemaId(),
                        i.getBaseSistema(), i.getIgvSistema(), i.getTotalSistema(), i.getDetalleDiferencia()))
                .toList();
        return new SirePropuestaResponse(
                p.getId(), p.getAnio(), p.getMes(), p.getRegistro(), p.getOrigen(), p.getTicket(),
                p.getEstado(), p.getTotalPropuesta(), p.getTotalSistema(),
                p.getCantidadPropuesta(), p.getCantidadSistema(), p.getCantidadDiferencias(),
                p.getGeneradaPor(), p.getGeneradaEn(), p.getConciliadaPor(), p.getConciliadaEn(), items);
    }

    private static ProblemaDto toDto(Problema p) {
        return new ProblemaDto(p.codigo(), p.severidad().name(), p.entidad(), p.entidadId(), p.comprobante(), p.mensaje());
    }

    private static YearMonth validarPeriodoMes(int anio, int mes) {
        if (anio < 2020 || anio > 2100 || mes < 1 || mes > 12) {
            throw new IllegalArgumentException("Indica un periodo válido (año 2020-2100, mes 1-12)");
        }
        return YearMonth.of(anio, mes);
    }

    private static String[] serieNumero(String comprobante) {
        int guion = comprobante.indexOf('-');
        return guion < 0 ? new String[]{"", comprobante}
                : new String[]{comprobante.substring(0, guion), comprobante.substring(guion + 1)};
    }

    private static String recortar(String t, int max) {
        return t == null ? "" : t.length() <= max ? t : t.substring(0, max);
    }
}
