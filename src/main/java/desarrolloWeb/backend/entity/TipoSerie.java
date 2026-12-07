package desarrolloWeb.backend.entity;

/* Serie y código SUNAT de cada tipo de comprobante. El correlativo se guarda en series_comprobante:
   una fila por serie, nunca se calcula sumando las ventas (eso permitía números duplicados). */
public enum TipoSerie {

    FACTURA("F001", "01"),
    BOLETA("B001", "03"),
    NOTA_CREDITO_FACTURA("FC01", "07"),
    NOTA_CREDITO_BOLETA("BC01", "07"),
    NOTA_DEBITO_FACTURA("FD01", "08"),
    NOTA_DEBITO_BOLETA("BD01", "08");

    private final String serie;
    private final String codigoSunat;

    TipoSerie(String serie, String codigoSunat) {
        this.serie = serie;
        this.codigoSunat = codigoSunat;
    }

    public String getSerie() {
        return serie;
    }

    public String getCodigoSunat() {
        return codigoSunat;
    }

    /* F001 para facturas, B001 para boletas */
    public static TipoSerie paraVenta(TipoComprobante tipo) {
        return tipo == TipoComprobante.FACTURA ? FACTURA : BOLETA;
    }

    /* FC01/BC01 para crédito, FD01/BD01 para débito, según el comprobante afectado */
    public static TipoSerie paraNota(TipoNota tipo, TipoComprobante afectado) {
        boolean factura = afectado == TipoComprobante.FACTURA;
        return switch (tipo) {
            case CREDITO -> factura ? NOTA_CREDITO_FACTURA : NOTA_CREDITO_BOLETA;
            case DEBITO -> factura ? NOTA_DEBITO_FACTURA : NOTA_DEBITO_BOLETA;
        };
    }
}
