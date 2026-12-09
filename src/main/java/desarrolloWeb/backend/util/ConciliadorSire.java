package desarrolloWeb.backend.util;

import desarrolloWeb.backend.entity.SirePropuesta.Registro;
import desarrolloWeb.backend.entity.SirePropuestaItem.EstadoComprobante;
import desarrolloWeb.backend.entity.SirePropuestaItem.ResultadoCruce;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/* Lógica pura de comparación SIRE (Propuesta SUNAT vs Registro propio) y generación del TXT oficial (RVIE 140400 / RCE 080400). */
public final class ConciliadorSire {

    private static final DateTimeFormatter FECHA_DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_ISO = DateTimeFormatter.ISO_LOCAL_DATE;

    public record LineaSire(String tipoComprobante, String serie, String numero, LocalDate fechaEmision,
                            String tipoDocContraparte, String documentoContraparte, String razonSocial,
                            BigDecimal baseImponible, BigDecimal igv, BigDecimal otrosTributos,
                            BigDecimal importeTotal, String moneda, EstadoComprobante estado,
                            String refSistemaTipo, Long refSistemaId) {

        public LineaSire {
            baseImponible = monto(baseImponible);
            igv = monto(igv);
            otrosTributos = monto(otrosTributos);
            importeTotal = monto(importeTotal);
            moneda = moneda == null || moneda.isBlank() ? "PEN" : moneda.trim().toUpperCase(Locale.ROOT);
            estado = estado == null ? EstadoComprobante.ACTIVO : estado;
        }
    }

    public record ItemCruce(int orden, LineaSire vista, ResultadoCruce resultado,
                            String refSistemaTipo, Long refSistemaId,
                            BigDecimal baseSistema, BigDecimal igvSistema, BigDecimal totalSistema,
                            String detalleDiferencia) {
    }

    public record ResultadoCruceGlobal(BigDecimal totalPropuesta, BigDecimal totalSistema,
                                       int cantidadPropuesta, int cantidadSistema,
                                       int coincidencias, int diferencias, List<ItemCruce> items) {
    }

    private ConciliadorSire() {
    }

    public static ResultadoCruceGlobal cruzar(Registro registro, List<LineaSire> propuesta, List<LineaSire> sistema) {
        boolean incluirContraparte = registro == Registro.RCE;
        Map<String, LineaSire> mapaPropuesta = indexar(propuesta, incluirContraparte);
        Map<String, LineaSire> mapaSistema = indexar(sistema, incluirContraparte);

        List<ItemCruce> items = new ArrayList<>();
        int orden = 0;
        int coincidencias = 0;
        int diferencias = 0;

        for (Map.Entry<String, LineaSire> e : mapaPropuesta.entrySet()) {
            orden++;
            LineaSire p = e.getValue();
            LineaSire s = mapaSistema.remove(e.getKey());
            if (s == null) {
                diferencias++;
                items.add(new ItemCruce(orden, p, ResultadoCruce.SOLO_PROPUESTA, null, null,
                        null, null, null,
                        "Presente en la propuesta SIRE pero no registrado en el sistema."));
                continue;
            }
            if (p.estado() != s.estado()) {
                diferencias++;
                items.add(new ItemCruce(orden, p, ResultadoCruce.DIFERENCIA_ESTADO, s.refSistemaTipo(), s.refSistemaId(),
                        s.baseImponible(), s.igv(), s.importeTotal(),
                        "Estado distinto: propuesta " + p.estado() + " vs sistema " + s.estado() + "."));
                continue;
            }
            if (!mismosMontos(p, s)) {
                diferencias++;
                items.add(new ItemCruce(orden, p, ResultadoCruce.DIFERENCIA_MONTO, s.refSistemaTipo(), s.refSistemaId(),
                        s.baseImponible(), s.igv(), s.importeTotal(),
                        describirDiferenciaMonto(p, s)));
                continue;
            }
            coincidencias++;
            items.add(new ItemCruce(orden, p, ResultadoCruce.COINCIDE, s.refSistemaTipo(), s.refSistemaId(),
                    s.baseImponible(), s.igv(), s.importeTotal(), null));
        }

        for (LineaSire s : mapaSistema.values()) {
            orden++;
            diferencias++;
            items.add(new ItemCruce(orden, s, ResultadoCruce.SOLO_SISTEMA, s.refSistemaTipo(), s.refSistemaId(),
                    s.baseImponible(), s.igv(), s.importeTotal(),
                    "Registrado en el sistema pero ausente en la propuesta SIRE."));
        }

        return new ResultadoCruceGlobal(
                sumarNeto(propuesta),
                sumarNeto(sistema),
                propuesta.size(),
                sistema.size(),
                coincidencias,
                diferencias,
                List.copyOf(items));
    }

    /* Parsea líneas importadas de una propuesta SIRE (separadas por "|" o ";").
       Formato aceptado (9+ columnas):
       tipo(01/03/07/08) | serie | numero | fecha(yyyy-MM-dd o dd/MM/yyyy) | tipoDoc(6/1) | documento | razonSocial | base | igv | total [| estado] */
    public static List<LineaSire> parsearPropuesta(String contenido) {
        if (contenido == null || contenido.isBlank()) {
            throw new IllegalArgumentException("El contenido de la propuesta SIRE está vacío");
        }
        List<LineaSire> lineas = new ArrayList<>();
        String[] filas = contenido.replace("\r\n", "\n").replace("\r", "\n").split("\n");
        for (int idx = 0; idx < filas.length; idx++) {
            String fila = filas[idx].trim();
            if (fila.isEmpty()) {
                continue;
            }
            String separador = fila.contains("|") ? "\\|" : fila.contains(";") ? ";" : ",";
            String[] cols = fila.split(separador, -1);
            if (idx == 0 && cols.length > 0 && cols[0].trim().equalsIgnoreCase("tipo")) {
                continue;
            }
            if (cols.length < 10) {
                throw new IllegalArgumentException("La línea " + (idx + 1)
                        + " no tiene las 10 columnas mínimas (tipo|serie|numero|fecha|tipoDoc|documento|razonSocial|base|igv|total)");
            }
            String tipo = cols[0].trim();
            String serie = cols[1].trim().toUpperCase(Locale.ROOT);
            String numero = cols[2].trim();
            LocalDate fecha = parsearFecha(cols[3].trim(), idx + 1);
            String tipoDoc = cols[4].trim();
            String doc = cols[5].trim();
            String razon = cols[6].trim();
            BigDecimal base = parsearDecimal(cols[7], idx + 1, "base");
            BigDecimal igv = parsearDecimal(cols[8], idx + 1, "igv");
            BigDecimal total = parsearDecimal(cols[9], idx + 1, "total");
            EstadoComprobante estado = cols.length > 10 && cols[10].trim().equalsIgnoreCase("ANULADO")
                    ? EstadoComprobante.ANULADO : EstadoComprobante.ACTIVO;
            lineas.add(new LineaSire(tipo, serie, numero, fecha, tipoDoc, doc, razon,
                    base, igv, BigDecimal.ZERO, total, "PEN", estado, null, null));
        }
        if (lineas.isEmpty()) {
            throw new IllegalArgumentException("No se encontraron comprobantes válidos en la propuesta");
        }
        return List.copyOf(lineas);
    }

    /* Nombre oficial SIRE (Anexos R.S. 112-2021/SUNAT):
       LE + RUC(11) + AAAA + MM + 00 + LIBRO(140400|080400) + OPORTUNIDAD(02=Reemplazo) + OPERACION(1) + CONTENIDO(1|0) + MONEDA(1) + SIRE(2) + CORRELATIVO(00) */
    public static String nombreArchivoReemplazo(String ruc, int anio, int mes, Registro registro, boolean conDatos) {
        String codigoLibro = registro == Registro.RVIE ? "140400" : "080400";
        String rucSeguro = ruc == null || ruc.isBlank() ? "00000000000" : ruc.trim();
        return String.format("LE%s%d%02d00%s021%d1200.txt", rucSeguro, anio, mes, codigoLibro, conDatos ? 1 : 0);
    }

    public static byte[] generarTxtReemplazo(String rucEmisor, String razonEmisor, int anio, int mes,
                                             Registro registro, List<LineaSire> lineas) {
        String periodo = String.format("%d%02d", anio, mes);
        String ruc = rucEmisor == null ? "" : rucEmisor.trim();
        String razon = razonEmisor == null ? "" : razonEmisor.trim();
        List<String> salida = new ArrayList<>();
        for (LineaSire l : lineas) {
            boolean anulado = l.estado() == EstadoComprobante.ANULADO;
            int signo = !anulado && "07".equals(l.tipoComprobante()) ? -1 : 1;
            BigDecimal base = anulado ? BigDecimal.ZERO : l.baseImponible().multiply(BigDecimal.valueOf(signo));
            BigDecimal igv = anulado ? BigDecimal.ZERO : l.igv().multiply(BigDecimal.valueOf(signo));
            BigDecimal total = anulado ? BigDecimal.ZERO : l.importeTotal().multiply(BigDecimal.valueOf(signo));
            if (registro == Registro.RVIE) {
                salida.add(unir(
                        ruc, razon, periodo, l.tipoComprobante() + "-" + l.serie() + "-" + normalizarNumero(l.numero()),
                        l.fechaEmision().format(FECHA_DMY), "", l.tipoComprobante(), l.serie(), normalizarNumero(l.numero()),
                        "", l.tipoDocContraparte(), l.documentoContraparte(), recortar(l.razonSocial(), 100),
                        "0.00", textoMonto(base), "0.00", textoMonto(igv), "0.00", "0.00", "0.00", "0.00",
                        "0.00", "0.00", "0.00", "0.00", textoMonto(total), l.moneda(), "1.000",
                        "", "", "", "", "", anulado ? "2" : "1"));
            } else {
                salida.add(unir(
                        ruc, razon, periodo, l.documentoContraparte() + "-" + l.tipoComprobante() + "-" + l.serie() + "-" + normalizarNumero(l.numero()),
                        l.fechaEmision().format(FECHA_DMY), "", l.tipoComprobante(), l.serie(), "", normalizarNumero(l.numero()),
                        "", l.tipoDocContraparte(), l.documentoContraparte(), recortar(l.razonSocial(), 100),
                        textoMonto(base), textoMonto(igv), "0.00", "0.00", "0.00", "0.00", "0.00",
                        "0.00", "0.00", "0.00", textoMonto(total), l.moneda(), "1.000",
                        "", "", "", "", "", "", "", "", anulado ? "2" : "1"));
            }
        }
        String contenido = salida.isEmpty() ? "" : String.join("\r\n", salida) + "\r\n";
        return contenido.getBytes(StandardCharsets.ISO_8859_1);
    }

    private static Map<String, LineaSire> indexar(List<LineaSire> lineas, boolean incluirContraparte) {
        Map<String, LineaSire> mapa = new LinkedHashMap<>();
        for (LineaSire l : lineas) {
            String clave = clave(l, incluirContraparte);
            mapa.putIfAbsent(clave, l);
        }
        return mapa;
    }

    private static String clave(LineaSire l, boolean incluirContraparte) {
        String base = l.tipoComprobante().trim() + "|" + l.serie().trim().toUpperCase(Locale.ROOT)
                + "|" + normalizarNumero(l.numero());
        return incluirContraparte ? l.documentoContraparte().trim() + "|" + base : base;
    }

    public static String normalizarNumero(String numero) {
        if (numero == null) {
            return "";
        }
        String limpio = numero.trim().replaceFirst("^0+(?!$)", "");
        return limpio.isEmpty() ? "0" : limpio;
    }

    private static boolean mismosMontos(LineaSire p, LineaSire s) {
        return p.baseImponible().compareTo(s.baseImponible()) == 0
                && p.igv().compareTo(s.igv()) == 0
                && p.importeTotal().compareTo(s.importeTotal()) == 0;
    }

    private static String describirDiferenciaMonto(LineaSire p, LineaSire s) {
        return String.format("Diferencia de importes: propuesta [Base %s, IGV %s, Total %s] vs sistema [Base %s, IGV %s, Total %s].",
                p.baseImponible(), p.igv(), p.importeTotal(),
                s.baseImponible(), s.igv(), s.importeTotal());
    }

    private static BigDecimal sumarNeto(List<LineaSire> lineas) {
        BigDecimal total = BigDecimal.ZERO;
        for (LineaSire l : lineas) {
            if (l.estado() == EstadoComprobante.ANULADO) {
                continue;
            }
            BigDecimal importe = l.importeTotal();
            if ("07".equals(l.tipoComprobante())) {
                importe = importe.negate();
            }
            total = total.add(importe);
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal monto(BigDecimal m) {
        return (m == null ? BigDecimal.ZERO : m).setScale(2, RoundingMode.HALF_UP);
    }

    private static String textoMonto(BigDecimal m) {
        return monto(m).toPlainString();
    }

    private static LocalDate parsearFecha(String texto, int linea) {
        try {
            return texto.contains("/")
                    ? LocalDate.parse(texto, FECHA_DMY)
                    : LocalDate.parse(texto, FECHA_ISO);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Fecha inválida en la línea " + linea + ": '" + texto + "'");
        }
    }

    private static BigDecimal parsearDecimal(String texto, int linea, String campo) {
        try {
            return new BigDecimal(texto.trim()).setScale(2, RoundingMode.HALF_UP);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Importe inválido en la línea " + linea + " (" + campo + "): '" + texto + "'");
        }
    }

    private static String unir(String... campos) {
        StringBuilder sb = new StringBuilder();
        for (String c : campos) {
            sb.append(c == null ? "" : c.replace("|", " ")).append('|');
        }
        return sb.toString();
    }

    private static String recortar(String t, int max) {
        return t == null ? "" : t.length() <= max ? t : t.substring(0, max);
    }
}
