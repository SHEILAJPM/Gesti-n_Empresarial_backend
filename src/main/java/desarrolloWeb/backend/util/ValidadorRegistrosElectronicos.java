package desarrolloWeb.backend.util;

import desarrolloWeb.backend.entity.EstadoBaja;
import desarrolloWeb.backend.entity.EstadoSunat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/* Validaciones previas a la exportación de registros electrónicos (SIRE RVIE/RCE y PLE).
   Funciones puras sin acceso a base de datos, operadas con BigDecimal. */
public final class ValidadorRegistrosElectronicos {

    private static final BigDecimal TOLERANCIA_REDONDEO = new BigDecimal("0.01");

    public enum Severidad {
        ERROR, ADVERTENCIA
    }

    public record Problema(String codigo, Severidad severidad, String entidad, Long entidadId,
                           String comprobante, String mensaje) {
    }

    public record Resultado(boolean valido, List<Problema> errores, List<Problema> advertencias) {
    }

    public record RegistroVenta(Long id, String entidad, String tipoSunat, String numeroComprobante, LocalDate fecha,
                                String documentoCliente, boolean anulada, EstadoSunat estadoSunat,
                                EstadoBaja estadoBaja, BigDecimal base, BigDecimal igv, BigDecimal total) {
    }

    public record RegistroCompra(Long id, String numeroComprobante, LocalDate fecha, String rucProveedor,
                                 String razonSocialProveedor, BigDecimal base, BigDecimal igv, BigDecimal total) {
    }

    private final ValidadorDocumento validadorDocumento = new ValidadorDocumento();

    public Resultado validarVentas(List<RegistroVenta> registros, boolean periodoCerrado) {
        List<Problema> errores = new ArrayList<>();
        List<Problema> advertencias = new ArrayList<>();
        if (periodoCerrado) {
            errores.add(new Problema("PERIODO_CERRADO", Severidad.ERROR, "PERIODO", null, "-",
                    "El periodo tributario está CERRADO: no admite nuevas exportaciones de reemplazo o modificaciones."));
        }
        Set<String> claves = new HashSet<>();
        for (RegistroVenta r : registros) {
            String numero = r.numeroComprobante() == null ? "" : r.numeroComprobante().trim().toUpperCase();
            if (!numeroValido(numero)) {
                errores.add(new Problema("NUMERO_INVALIDO", Severidad.ERROR, r.entidad(), r.id(), numero,
                        "El número de comprobante '" + numero + "' no cumple el formato SERIE-CORRELATIVO."));
            }
            String clave = r.tipoSunat() + "|" + normalizarSerieNumero(numero);
            if (!claves.add(clave)) {
                errores.add(new Problema("COMPROBANTE_DUPLICADO", Severidad.ERROR, r.entidad(), r.id(), numero,
                        "Comprobante duplicado en el periodo (" + r.tipoSunat() + " " + numero + ")."));
            }
            if (r.estadoSunat() != EstadoSunat.ACEPTADO) {
                errores.add(new Problema("COMPROBANTE_SIN_ACEPTAR", Severidad.ERROR, r.entidad(), r.id(), numero,
                        "El comprobante " + numero + " aún no está ACEPTADO por SUNAT (estado actual: "
                                + r.estadoSunat() + ")."));
            }
            if (r.anulada() && r.estadoSunat() == EstadoSunat.ACEPTADO
                    && (r.estadoBaja() == EstadoBaja.ERROR || r.estadoBaja() == EstadoBaja.PENDIENTE)) {
                advertencias.add(new Problema("BAJA_PENDIENTE", Severidad.ADVERTENCIA, r.entidad(), r.id(), numero,
                        "La venta " + numero + " está anulada pero su comunicación de baja sigue en estado "
                                + r.estadoBaja() + "."));
            }
            validarDocumentoContraparteVenta(r, errores, numero);
            validarCuadratura(r.entidad(), r.id(), numero, r.base(), r.igv(), r.total(), errores);
        }
        return new Resultado(errores.isEmpty(), List.copyOf(errores), List.copyOf(advertencias));
    }

    public Resultado validarCompras(List<RegistroCompra> registros, boolean periodoCerrado) {
        List<Problema> errores = new ArrayList<>();
        List<Problema> advertencias = new ArrayList<>();
        if (periodoCerrado) {
            errores.add(new Problema("PERIODO_CERRADO", Severidad.ERROR, "PERIODO", null, "-",
                    "El periodo tributario está CERRADO: no admite nuevas exportaciones de reemplazo o modificaciones."));
        }
        Set<String> claves = new HashSet<>();
        for (RegistroCompra c : registros) {
            String ruc = c.rucProveedor() == null ? "" : c.rucProveedor().trim();
            String numero = c.numeroComprobante() == null ? "" : c.numeroComprobante().trim().toUpperCase();
            if (!validadorDocumento.esRuc(ruc)) {
                errores.add(new Problema("PROVEEDOR_RUC_INVALIDO", Severidad.ERROR, "COMPRA", c.id(), numero,
                        "El proveedor '" + c.razonSocialProveedor() + "' tiene un RUC inválido ('" + ruc + "')."));
            }
            if (!numeroValido(numero)) {
                errores.add(new Problema("NUMERO_INVALIDO", Severidad.ERROR, "COMPRA", c.id(), numero,
                        "El comprobante de compra '" + numero + "' no cumple el formato SERIE-CORRELATIVO."));
            }
            String clave = ruc + "|" + normalizarSerieNumero(numero);
            if (!claves.add(clave)) {
                errores.add(new Problema("COMPRA_DUPLICADA", Severidad.ERROR, "COMPRA", c.id(), numero,
                        "Compra duplicada para el proveedor " + ruc + " y comprobante " + numero + "."));
            }
            validarCuadratura("COMPRA", c.id(), numero, c.base(), c.igv(), c.total(), errores);
        }
        return new Resultado(errores.isEmpty(), List.copyOf(errores), List.copyOf(advertencias));
    }

    private void validarDocumentoContraparteVenta(RegistroVenta r, List<Problema> errores, String numero) {
        String doc = r.documentoCliente() == null ? "" : r.documentoCliente().trim();
        boolean exigeRuc = "01".equals(r.tipoSunat()) || (numero.startsWith("F"));
        if (exigeRuc) {
            if (!validadorDocumento.esRuc(doc)) {
                errores.add(new Problema("CLIENTE_RUC_INVALIDO", Severidad.ERROR, r.entidad(), r.id(), numero,
                        "El comprobante " + numero + " requiere un RUC válido de 11 dígitos (actual: '" + doc + "')."));
            }
        } else if (!validadorDocumento.esDni(doc) && !validadorDocumento.esRuc(doc)) {
            errores.add(new Problema("CLIENTE_DOCUMENTO_INVALIDO", Severidad.ERROR, r.entidad(), r.id(), numero,
                    "El comprobante " + numero + " tiene un documento de cliente inválido ('" + doc + "')."));
        }
    }

    private static void validarCuadratura(String entidad, Long id, String numero,
                                          BigDecimal base, BigDecimal igv, BigDecimal total,
                                          List<Problema> errores) {
        if (base == null || igv == null || total == null) {
            errores.add(new Problema("MONTOS_INCOMPLETOS", Severidad.ERROR, entidad, id, numero,
                    "El comprobante " + numero + " tiene importes nulos."));
            return;
        }
        BigDecimal esperado = base.setScale(2, RoundingMode.HALF_UP)
                .add(igv.setScale(2, RoundingMode.HALF_UP));
        BigDecimal diferencia = esperado.subtract(total.setScale(2, RoundingMode.HALF_UP)).abs();
        if (diferencia.compareTo(TOLERANCIA_REDONDEO) > 0) {
            errores.add(new Problema("DESCUADRE_MONTO", Severidad.ERROR, entidad, id, numero,
                    "El comprobante " + numero + " no cuadra: base (" + base + ") + IGV (" + igv
                            + ") != total (" + total + ")."));
        }
    }

    private static boolean numeroValido(String numero) {
        int guion = numero.indexOf('-');
        if (guion <= 0 || guion == numero.length() - 1) {
            return false;
        }
        String correlativo = numero.substring(guion + 1);
        return correlativo.matches("\\d{1,12}");
    }

    private static String normalizarSerieNumero(String numero) {
        int guion = numero.indexOf('-');
        if (guion < 0) {
            return numero;
        }
        String serie = numero.substring(0, guion).trim().toUpperCase();
        String corr = numero.substring(guion + 1).replaceFirst("^0+(?!$)", "");
        return serie + "-" + corr;
    }
}
