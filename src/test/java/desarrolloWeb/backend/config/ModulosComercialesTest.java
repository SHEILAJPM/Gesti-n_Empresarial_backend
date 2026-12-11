package desarrolloWeb.backend.config;

import desarrolloWeb.backend.entity.Cliente;
import desarrolloWeb.backend.entity.Pago;
import desarrolloWeb.backend.entity.Producto;
import desarrolloWeb.backend.entity.Proveedor;
import desarrolloWeb.backend.entity.TipoDocumento;
import desarrolloWeb.backend.repository.ClienteRepository;
import desarrolloWeb.backend.repository.PagoRepository;
import desarrolloWeb.backend.repository.ProductoRepository;
import desarrolloWeb.backend.repository.ProveedorRepository;
import desarrolloWeb.backend.service.PortalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/* Sedes, almacenes, cotizaciones, órdenes de compra, conciliación, metas y exportación a SUNAT, por la API */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Sedes, almacenes, cotizaciones, órdenes de compra, banco, metas y SUNAT")
class ModulosComercialesTest {

    private static final LocalDate HOY = LocalDate.now(PortalService.ZONA);

    @Autowired private MockMvc mvc;
    @Autowired private ProductoRepository productoRepository;
    @Autowired private ClienteRepository clienteRepository;
    @Autowired private ProveedorRepository proveedorRepository;
    @Autowired private PagoRepository pagoRepository;

    private Producto papel;

    @BeforeEach
    void setUp() throws Exception {
        Producto p = new Producto();
        p.setCodigo("PAP-01");
        p.setDescripcion("Papel A4");
        p.setUnidad("NIU");
        p.setValorUnitario(new BigDecimal("10.00"));
        p.setStockMinimo(BigDecimal.ZERO);
        papel = productoRepository.save(p);
        clienteRepository.save(new Cliente("20555666777", "Comercial Lima S.A.C.", TipoDocumento.RUC));
        proveedorRepository.save(new Proveedor("20123456789", "Distribuidora ACME S.A.C.", null));
        // 50 en el almacén principal
        json(post("/api/inventario/movimientos"), "admin", "Admin123",
                "{\"operacion\":\"ENTRADA\",\"motivo\":\"SALDO_INICIAL\",\"lineas\":[{\"productoId\":" + papel.getId() + ",\"cantidad\":50,\"costoUnitario\":8.50}]}");
    }

    private String json(MockHttpServletRequestBuilder req, String usuario, String clave, String cuerpo) throws Exception {
        return mvc.perform(req.with(httpBasic(usuario, clave)).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andReturn().getResponse().getContentAsString();
    }

    private static String id(String respuesta) {
        return respuesta.replaceAll("^\\{\"id\":(\\d+).*$", "$1");
    }

    @Test
    @DisplayName("Sedes: RRHH las consulta, solo el administrador las crea y siempre queda una activa")
    void sedes() throws Exception {
        String sede = "{\"nombre\":\"Sucursal\",\"latitud\":-12.05,\"longitud\":-77.11,\"radioMetros\":200,\"precisionMaxima\":100}";
        mvc.perform(post("/api/sedes").with(httpBasic("rrhh1", "Rrhh123")).contentType(MediaType.APPLICATION_JSON).content(sede))
                .andExpect(status().isForbidden());
        String creada = mvc.perform(post("/api/sedes").with(httpBasic("admin", "Admin123")).contentType(MediaType.APPLICATION_JSON).content(sede))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        mvc.perform(get("/api/sedes").with(httpBasic("rrhh1", "Rrhh123"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(patch("/api/sedes/" + id(creada) + "/estado?activa=false").with(httpBasic("admin", "Admin123")))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Almacenes: el traslado mueve stock entre almacenes y la venta sale del almacén elegido")
    void almacenes() throws Exception {
        String callao = mvc.perform(post("/api/almacenes").with(httpBasic("administracion1", "AdminArea123"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"codigo\":\"CALLAO\",\"nombre\":\"Almacén Callao\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String callaoId = id(callao);

        mvc.perform(post("/api/inventario/movimientos").with(httpBasic("admin", "Admin123")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operacion\":\"TRASLADO\",\"almacenDestinoId\":" + callaoId + ",\"lineas\":[{\"productoId\":"
                                + papel.getId() + ",\"cantidad\":20}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(2));

        // No hay 30 en Callao
        mvc.perform(post("/api/ventas").with(httpBasic("admin", "Admin123")).contentType(MediaType.APPLICATION_JSON)
                        .content(venta("F001-901", 30, callaoId)))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/ventas").with(httpBasic("admin", "Admin123")).contentType(MediaType.APPLICATION_JSON)
                        .content(venta("F001-902", 5, callaoId)))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/inventario").with(httpBasic("admin", "Admin123")))
                .andExpect(jsonPath("$[?(@.codigo == 'PAP-01')].stock").value(45.0))
                .andExpect(jsonPath("$[?(@.codigo == 'PAP-01')].porAlmacen[?(@.almacen == 'Almacén Callao')].stock").value(15.0))
                .andExpect(jsonPath("$[?(@.codigo == 'PAP-01')].porAlmacen[?(@.almacen == 'Almacén principal')].stock").value(30.0));

        // Con stock no se puede desactivar
        mvc.perform(patch("/api/almacenes/" + callaoId + "/estado?activo=false").with(httpBasic("admin", "Admin123")))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Rol Almacén: crea su almacén, traslada, hace el conteo físico y ve el historial; Vendedor no edita almacenes")
    void rolAlmacen() throws Exception {
        var almacenero = user("almacen.prueba").roles("ALMACEN");
        mvc.perform(post("/api/almacenes").with(user("vendedor.prueba").roles("VENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"codigo\":\"SUR\",\"nombre\":\"Almacén Sur\"}"))
                .andExpect(status().isForbidden());
        String sur = mvc.perform(post("/api/almacenes").with(almacenero)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"codigo\":\"SUR\",\"nombre\":\"Almacén Sur\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String surId = id(sur);

        // Traslado de 12 al almacén Sur y conteo físico: allí solo hay 10 (faltan 2)
        mvc.perform(post("/api/inventario/movimientos").with(almacenero).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operacion\":\"TRASLADO\",\"almacenDestinoId\":" + surId + ",\"lineas\":[{\"productoId\":"
                                + papel.getId() + ",\"cantidad\":12}]}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/inventario/movimientos").with(almacenero).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operacion\":\"AJUSTE\",\"almacenId\":" + surId + ",\"referencia\":\"Conteo físico\",\"lineas\":[{\"productoId\":"
                                + papel.getId() + ",\"cantidad\":10}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].tipo").value("SALIDA"))
                .andExpect(jsonPath("$[0].cantidad").value(2.0));

        // Historial del almacén Sur: el ajuste primero, luego la entrada del traslado; nada del principal
        mvc.perform(get("/api/inventario/almacenes/" + surId + "/movimientos").with(almacenero))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].motivo").value("AJUSTE"))
                .andExpect(jsonPath("$[1].motivo").value("TRASLADO_ENTRADA"))
                .andExpect(jsonPath("$[1].saldoAlmacen").value(12.0));
        mvc.perform(get("/api/inventario").with(almacenero))
                .andExpect(jsonPath("$[?(@.codigo == 'PAP-01')].stock").value(48.0));
    }

    @Test
    @DisplayName("Idempotencia: la misma Idempotency-Key no duplica la venta ni descuenta el stock dos veces")
    void idempotenciaDeVenta() throws Exception {
        String cuerpo = "{\"documentoCliente\":\"20555666777\",\"fecha\":\"" + HOY
                + "\",\"items\":[{\"productoId\":" + papel.getId()
                + ",\"codigo\":\"PAP-01\",\"descripcion\":\"Papel A4\",\"unidad\":\"NIU\",\"cantidad\":5,"
                + "\"valorUnitario\":10.00}]}";

        String primera = mvc.perform(post("/api/ventas").with(httpBasic("admin", "Admin123"))
                        .header("Idempotency-Key", "e2e-idem-1")
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        // Reintento exacto (por ejemplo, tras un timeout): misma venta, sin segundo descuento de stock
        String repetida = mvc.perform(post("/api/ventas").with(httpBasic("admin", "Admin123"))
                        .header("Idempotency-Key", "e2e-idem-1")
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        assertThat(id(repetida)).isEqualTo(id(primera));

        mvc.perform(get("/api/inventario").with(httpBasic("admin", "Admin123")))
                .andExpect(jsonPath("$[?(@.codigo == 'PAP-01')].stock").value(45.0));

        // La misma clave con otro cuerpo se rechaza: no es un reintento, es otra operación
        mvc.perform(post("/api/ventas").with(httpBasic("admin", "Admin123"))
                        .header("Idempotency-Key", "e2e-idem-1")
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo.replace("\"cantidad\":5", "\"cantidad\":6")))
                .andExpect(status().isConflict());

        // Una clave distinta sí crea otra venta
        mvc.perform(post("/api/ventas").with(httpBasic("admin", "Admin123"))
                        .header("Idempotency-Key", "e2e-idem-2")
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/inventario").with(httpBasic("admin", "Admin123")))
                .andExpect(jsonPath("$[?(@.codigo == 'PAP-01')].stock").value(40.0));
    }

    private String venta(String numero, int cantidad, String almacenId) {
        return "{\"documentoCliente\":\"20555666777\",\"numeroComprobante\":\"" + numero + "\",\"fecha\":\"" + HOY
                + "\",\"almacenId\":" + almacenId + ",\"items\":[{\"productoId\":" + papel.getId()
                + ",\"codigo\":\"PAP-01\",\"descripcion\":\"Papel A4\",\"unidad\":\"NIU\",\"cantidad\":" + cantidad
                + ",\"valorUnitario\":10.00}]}";
    }

    @Test
    @DisplayName("Cotización: se crea, se convierte en factura una sola vez")
    void cotizacion() throws Exception {
        String cot = json(post("/api/cotizaciones"), "administracion1", "AdminArea123",
                "{\"documentoCliente\":\"20555666777\",\"validaHasta\":\"" + HOY.plusDays(10) + "\",\"items\":[{\"productoId\":"
                        + papel.getId() + ",\"codigo\":\"PAP-01\",\"descripcion\":\"Papel A4\",\"unidad\":\"NIU\",\"cantidad\":4,\"precio\":10}]}");
        assertThat(cot).contains("\"montoTotal\":47.20").contains("COT-");
        String cotId = id(cot);
        mvc.perform(post("/api/cotizaciones/" + cotId + "/convertir").with(httpBasic("administracion1", "AdminArea123"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipoComprobante").value("FACTURA"))
                .andExpect(jsonPath("$.montoTotal").value(47.20));
        mvc.perform(get("/api/cotizaciones/" + cotId).with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(jsonPath("$.estado").value("CONVERTIDA"));
        mvc.perform(post("/api/cotizaciones/" + cotId + "/convertir").with(httpBasic("administracion1", "AdminArea123"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Orden de compra: quien la pide no la aprueba; al recibirla se registra la compra y entra el stock")
    void ordenCompra() throws Exception {
        String oc = json(post("/api/ordenes-compra"), "administracion1", "AdminArea123",
                "{\"rucProveedor\":\"20123456789\",\"items\":[{\"productoId\":" + papel.getId()
                        + ",\"codigo\":\"PAP-01\",\"descripcion\":\"Papel A4\",\"unidad\":\"NIU\",\"cantidad\":10,\"precio\":8}]}");
        String ocId = id(oc);
        mvc.perform(post("/api/ordenes-compra/" + ocId + "/recibir").with(httpBasic("administracion1", "AdminArea123"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"numeroFactura\":\"F001-77\",\"fechaFactura\":\"" + HOY + "\"}"))
                .andExpect(status().isConflict());
        mvc.perform(patch("/api/ordenes-compra/" + ocId + "/aprobar").with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("APROBADA"));
        mvc.perform(post("/api/ordenes-compra/" + ocId + "/recibir").with(httpBasic("administracion1", "AdminArea123"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"numeroFactura\":\"F001-77\",\"fechaFactura\":\"" + HOY + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RECIBIDA"))
                .andExpect(jsonPath("$.compraId").exists());
        assertThat(productoRepository.findById(papel.getId()).orElseThrow().getStock()).isEqualByComparingTo("60");
    }

    @Test
    @DisplayName("Orden de compra: el mismo usuario que la pidió no puede aprobarla")
    void controlInterno() throws Exception {
        String oc = json(post("/api/ordenes-compra"), "admin", "Admin123",
                "{\"rucProveedor\":\"20123456789\",\"items\":[{\"descripcion\":\"Cajas\",\"unidad\":\"NIU\",\"cantidad\":1,\"precio\":50}]}");
        mvc.perform(patch("/api/ordenes-compra/" + id(oc) + "/aprobar").with(httpBasic("admin", "Admin123")))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Conciliación: un cargo del banco calza solo con el pago del mismo monto; la comisión se explica a mano")
    void conciliacion() throws Exception {
        Pago pago = new Pago();
        pago.setTipoBeneficiario("PROVEEDOR");
        pago.setProveedor(proveedorRepository.findByRuc("20123456789").orElseThrow());
        pago.setConcepto("Factura F001-101");
        pago.setMonto(new BigDecimal("118.00"));
        pago.setFechaProgramada(HOY.minusDays(2));
        pago.setFechaPago(LocalDateTime.now(PortalService.ZONA).minusDays(1));
        pago.setEstado("PAGADO");
        pagoRepository.save(pago);

        String hoy = HOY.toString();
        mvc.perform(post("/api/conciliacion/importar").with(httpBasic("contabilidad1", "Conta123")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lineas\":[{\"fecha\":\"" + hoy + "\",\"descripcion\":\"PAGO PROVEEDOR\",\"monto\":-118.00},"
                                + "{\"fecha\":\"" + hoy + "\",\"descripcion\":\"COMISION\",\"monto\":-15.00}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importados").value(2))
                .andExpect(jsonPath("$.conciliadosAutomaticamente").value(1));
        // El mismo extracto otra vez no duplica
        mvc.perform(post("/api/conciliacion/importar").with(httpBasic("contabilidad1", "Conta123")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lineas\":[{\"fecha\":\"" + hoy + "\",\"descripcion\":\"COMISION\",\"monto\":-15.00}]}"))
                .andExpect(jsonPath("$.duplicados").value(1));

        String lista = mvc.perform(get("/api/conciliacion?desde=" + hoy + "&hasta=" + hoy).with(httpBasic("contabilidad1", "Conta123")))
                .andReturn().getResponse().getContentAsString();
        String comision = lista.replaceAll("^.*\\{\"id\":(\\d+),\"fecha\":\"[^\"]+\",\"descripcion\":\"COMISION\".*$", "$1");
        mvc.perform(post("/api/conciliacion/" + comision + "/conciliar").with(httpBasic("contabilidad1", "Conta123"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"tipo\":\"MANUAL\",\"nota\":\"Comisión bancaria\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conciliadoTipo").value("MANUAL"));
        mvc.perform(get("/api/conciliacion/resumen?desde=" + hoy + "&hasta=" + hoy).with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(jsonPath("$.pendientes").value(0))
                .andExpect(jsonPath("$.cargos").value(-133.0));
        mvc.perform(get("/api/conciliacion?desde=" + hoy + "&hasta=" + hoy).with(httpBasic("rrhh1", "Rrhh123")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Metas: la comisión se calcula sobre lo vendido sin IGV si llega al umbral")
    void metas() throws Exception {
        mvc.perform(post("/api/ventas").with(httpBasic("administracion1", "AdminArea123")).contentType(MediaType.APPLICATION_JSON)
                .content(venta("F001-950", 10, "null"))).andExpect(status().isCreated());
        int anio = HOY.getYear();
        int mes = HOY.getMonthValue();
        mvc.perform(put("/api/metas/administracion1?anio=" + anio + "&mes=" + mes).with(httpBasic("admin", "Admin123"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"meta\":100,\"porcentajeComision\":0.05,\"umbral\":0.8}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.neto").value(100.0))
                .andExpect(jsonPath("$.alcanzaUmbral").value(true))
                .andExpect(jsonPath("$.comision").value(5.0));
        mvc.perform(get("/api/metas?anio=" + anio + "&mes=" + mes).with(httpBasic("rrhh1", "Rrhh123")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("PLE / SIRE: bloquea PLE 14.1 en periodo SIRE, exporta PLE 14.1 pre-SIRE y PLE Kárdex 12.1, y concilia SIRE")
    void ple() throws Exception {
        String creada = mvc.perform(post("/api/ventas").with(httpBasic("admin", "Admin123")).contentType(MediaType.APPLICATION_JSON)
                        .content(venta("F001-960", 1, "null"))).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String numero = creada.replaceAll("^.*\"numeroComprobante\":\"([^\"]+)\".*$", "$1");
        int anio = HOY.getYear();
        int mes = HOY.getMonthValue();

        // Periodo >= 2026-01 está obligado al SIRE: PLE 14.1 / 8.1 devuelve 409
        mvc.perform(get("/api/tributario/ple/ventas?anio=" + anio + "&mes=" + mes)
                        .with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isConflict());

        // Periodo previo a la obligatoriedad SIRE (2025-12): PLE 14.1 sigue disponible con formato oficial
        var preSire = mvc.perform(get("/api/tributario/ple/ventas?anio=2025&mes=12")
                        .with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isOk()).andReturn().getResponse();
        assertThat(preSire.getHeader("Content-Disposition")).contains("LE2000000000120251200140100");

        // PLE Kárdex 12.1 sigue vigente y exporta los movimientos del almacén
        var kardex = mvc.perform(get("/api/tributario/ple/kardex?anio=" + anio + "&mes=" + mes)
                        .with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isOk()).andReturn().getResponse();
        assertThat(kardex.getHeader("Content-Disposition")).contains("120100");
        assertThat(kardex.getContentAsString()).contains("PAP-01");

        // Flujo SIRE: validar -> generar propuesta RVIE & RCE -> descargar reemplazo ZIP -> conciliar -> cerrar periodo
        mvc.perform(get("/api/tributario/sire/validar?anio=" + anio + "&mes=" + mes)
                        .with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sireObligatorio").value(true))
                .andExpect(jsonPath("$.validoVentas").value(true));

        String rvie = mvc.perform(post("/api/tributario/sire/propuestas/generar")
                        .with(httpBasic("contabilidad1", "Conta123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anio\":" + anio + ",\"mes\":" + mes + ",\"registro\":\"RVIE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cantidadDiferencias").value(0))
                .andReturn().getResponse().getContentAsString();
        String rvieId = id(rvie);

        var zipResp = mvc.perform(get("/api/tributario/sire/reemplazo?anio=" + anio + "&mes=" + mes + "&registro=RVIE")
                        .with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isOk()).andReturn().getResponse();
        assertThat(zipResp.getHeader("Content-Disposition")).contains("140400021");
        assertThat(numero).isNotBlank();

        String rce = mvc.perform(post("/api/tributario/sire/propuestas/generar")
                        .with(httpBasic("contabilidad1", "Conta123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anio\":" + anio + ",\"mes\":" + mes + ",\"registro\":\"RCE\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String rceId = id(rce);

        mvc.perform(post("/api/tributario/sire/propuestas/" + rvieId + "/conciliar")
                        .with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CONCILIADA"));
        mvc.perform(post("/api/tributario/sire/propuestas/" + rceId + "/conciliar")
                        .with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isOk());

        mvc.perform(post("/api/tributario/sire/periodos/" + anio + "/" + mes + "/cerrar")
                        .with(httpBasic("contabilidad1", "Conta123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"observacion\":\"Cierre mensual SIRE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CERRADO"));

        mvc.perform(get("/api/tributario/ple/ventas?anio=2026&mes=1").with(httpBasic("rrhh1", "Rrhh123")))
                .andExpect(status().isForbidden());
    }
}
