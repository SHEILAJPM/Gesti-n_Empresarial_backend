package desarrolloWeb.backend.config;

import desarrolloWeb.backend.entity.Cliente;
import desarrolloWeb.backend.entity.Producto;
import desarrolloWeb.backend.entity.Proveedor;
import desarrolloWeb.backend.entity.EstadoVenta;
import desarrolloWeb.backend.entity.TipoComprobante;
import desarrolloWeb.backend.entity.TipoDocumento;
import desarrolloWeb.backend.entity.Venta;
import desarrolloWeb.backend.repository.ClienteRepository;
import desarrolloWeb.backend.repository.ProductoRepository;
import desarrolloWeb.backend.repository.ProveedorRepository;
import desarrolloWeb.backend.repository.VentaRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Matriz de seguridad")
class SecurityMatrizTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private ProveedorRepository proveedorRepository;
    @Autowired
    private VentaRepository ventaRepository;
    @Autowired
    private ProductoRepository productoRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private Long ventaId;

    @Test
    @DisplayName("ARCO · recibe solicitud pública y permite seguimiento con código aleatorio")
    void arcoRecibeYPermiteSeguimientoPublico() throws Exception {
        String respuesta = mockMvc.perform(post("/api/privacidad/arco")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipoDerecho\":\"ACCESO\",\"titularTipo\":\"DNI\","
                                + "\"titularDocumento\":\"12345678\",\"titularNombre\":\"Persona de prueba\","
                                + "\"correoContacto\":\"persona@example.pe\",\"detalleSolicitud\":\"Solicito acceso a mis datos\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fechaLimiteRespuesta").exists())
                .andReturn().getResponse().getContentAsString();
        String codigo = objectMapper.readTree(respuesta).get("codigoSeguimiento").asText();
        mockMvc.perform(get("/api/privacidad/arco/seguimiento/" + codigo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RECIBIDA"))
                .andExpect(jsonPath("$.titularDocumento").doesNotExist())
                .andExpect(jsonPath("$.datosExportadosJson").doesNotExist());
    }

    @Test
    @DisplayName("ARCO · solo Administración y RRHH consultan la bandeja de solicitudes")
    void arcoProtegeLaBandejaDeTramitacion() throws Exception {
        mockMvc.perform(get("/api/privacidad/arco").with(httpBasic("rrhh1", "Rrhh123")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/privacidad/arco").with(user("vendedor1").roles("VENDEDOR")))
                .andExpect(status().isForbidden());
    }

    @BeforeEach
    void setUp() {
        Cliente cliente = clienteRepository.save(new Cliente("10203040", "Carlos Mendoza", TipoDocumento.DNI));
        Venta venta = new Venta();
        venta.setCliente(cliente);
        venta.setTipoComprobante(TipoComprobante.BOLETA);
        venta.setNumeroComprobante("B001-900");
        venta.setFecha(LocalDate.of(2026, 8, 15));
        venta.setMontoSinIgv(new BigDecimal("300.00"));
        venta.setIgv(new BigDecimal("54.00"));
        venta.setMontoTotal(new BigDecimal("354.00"));
        venta.setTasaAplicada(new BigDecimal("0.1800"));
        venta.setEstado(EstadoVenta.EMITIDA);
        ventaId = ventaRepository.save(venta).getId();
    }

    @Test
    @DisplayName("01 · sin credenciales · GET /api/compras → 401 JSON")
    void caso01() throws Exception {
        mockMvc.perform(get("/api/compras"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.mensaje").exists());
    }

    @Test
    @DisplayName("02 · admin con clave incorrecta · GET /api/compras → 401 JSON")
    void caso02() throws Exception {
        mockMvc.perform(get("/api/compras").with(httpBasic("admin", "ClaveMala")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    @DisplayName("03 · rrhh1 · GET /api/compras → 403 JSON")
    void caso03() throws Exception {
        mockMvc.perform(get("/api/compras").with(httpBasic("rrhh1", "Rrhh123")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    @DisplayName("04 · contabilidad1 · GET /api/compras → 200")
    void caso04() throws Exception {
        mockMvc.perform(get("/api/compras").with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("05 · contabilidad1 · POST /api/compras → 201 (contabilidad registra facturas de compra)")
    void caso05() throws Exception {
        proveedorRepository.save(new Proveedor("20123456789", "Distribuidora ACME S.A.C.", null));
        mockMvc.perform(post("/api/compras").with(httpBasic("contabilidad1", "Conta123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ruc\":\"20123456789\",\"numeroComprobante\":\"F001-1\","
                                + "\"montoSinIgv\":100.00,\"fecha\":\"2026-08-10\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("06 · administracion1 · POST /api/proveedores → 201")
    void caso06() throws Exception {
        mockMvc.perform(post("/api/proveedores").with(httpBasic("administracion1", "AdminArea123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ruc\":\"20111222333\",\"razonSocial\":\"Proveedor Matriz S.A.C.\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("07 · administracion1 · GET /api/ventas → 200")
    void caso07() throws Exception {
        mockMvc.perform(get("/api/ventas").with(httpBasic("administracion1", "AdminArea123")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("08 · administracion1 · PATCH /api/ventas/{id}/anular → 403")
    void caso08() throws Exception {
        mockMvc.perform(patch("/api/ventas/" + ventaId + "/anular").with(httpBasic("administracion1", "AdminArea123")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("09 · contabilidad1 · PATCH /api/ventas/{id}/anular → 200")
    void caso09() throws Exception {
        mockMvc.perform(patch("/api/ventas/" + ventaId + "/anular").with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ANULADA"));
    }

    @Test
    @DisplayName("10 · administracion1 · GET /api/tributario/resumen → 403")
    void caso10() throws Exception {
        mockMvc.perform(get("/api/tributario/resumen?desde=2026-08-01&hasta=2026-08-31")
                        .with(httpBasic("administracion1", "AdminArea123")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("11 · contabilidad1 · PUT /api/tributario/configuracion/IGV → 403")
    void caso11() throws Exception {
        mockMvc.perform(put("/api/tributario/configuracion/IGV").with(httpBasic("contabilidad1", "Conta123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tasa\":0.1800}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("12 · admin · PUT /api/tributario/configuracion/IGV → 200")
    void caso12() throws Exception {
        mockMvc.perform(put("/api/tributario/configuracion/IGV").with(httpBasic("admin", "Admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tasa\":0.1800}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("IGV"));
    }

    @Test
    @DisplayName("Regresión · rrhh1 · GET /api/personal → 200 (personal sigue funcionando)")
    void regresionPersonal() throws Exception {
        mockMvc.perform(get("/api/personal").with(httpBasic("rrhh1", "Rrhh123")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Login · contabilidad1 · GET /api/personal → 200 y POST → 403 (solo consulta para pagos)")
    void contabilidadConsultaPersonal() throws Exception {
        mockMvc.perform(get("/api/personal").with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/personal").with(httpBasic("contabilidad1", "Conta123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Login · sin credenciales desde el frontend → 401 sin WWW-Authenticate")
    void frontendSinVentanaNativa() throws Exception {
        mockMvc.perform(get("/api/auth/me").header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("WWW-Authenticate"));
    }

    @Test
    @DisplayName("Regresión · contabilidad1 · GET /api/tributario/resumen → 200 (sin compras, por pagar = débito 54.00)")
    void regresionResumen() throws Exception {
        mockMvc.perform(get("/api/tributario/resumen?desde=2026-08-01&hasta=2026-08-31")
                        .with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.igvVentas").value(54.00))
                .andExpect(jsonPath("$.igvPorPagar").value(54.00));
    }

    @Test
    @DisplayName("Planilla · contabilidad1 · POST /api/planillas/generar → 403 (la genera RRHH)")
    void planillaContabilidadNoGenera() throws Exception {
        mockMvc.perform(post("/api/planillas/generar").with(httpBasic("contabilidad1", "Conta123"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"anio\":2026,\"mes\":9}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Planilla · rrhh1 · PATCH /api/planillas/1/aprobar → 403 (la aprueba Contabilidad)")
    void planillaRrhhNoAprueba() throws Exception {
        mockMvc.perform(patch("/api/planillas/1/aprobar").with(httpBasic("rrhh1", "Rrhh123"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"fechaPago\":\"2026-09-30\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Planilla · contabilidad1 · GET /api/planillas → 200")
    void planillaContabilidadConsulta() throws Exception {
        mockMvc.perform(get("/api/planillas").with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isOk());
    }

    // ---------- Vendedor: vende, pero no anula, no corrige ni ve finanzas ----------

    private static org.springframework.test.web.servlet.request.RequestPostProcessor vendedor() {
        return org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                .user("vendedor.prueba").roles("VENDEDOR");
    }

    @Test
    @DisplayName("Vendedor · emite una boleta → 201")
    void vendedorEmiteBoleta() throws Exception {
        mockMvc.perform(post("/api/ventas").with(vendedor()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentoCliente\":\"10203040\",\"numeroComprobante\":\"B001-901\",\"fecha\":\""
                                + LocalDate.now() + "\",\"items\":[{\"descripcion\":\"Mouse\",\"unidad\":\"NIU\","
                                + "\"cantidad\":1,\"valorUnitario\":40}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipoComprobante").value("BOLETA"));
    }

    @Test
    @DisplayName("Vendedor · consulta ventas, clientes y productos → 200")
    void vendedorConsulta() throws Exception {
        mockMvc.perform(get("/api/ventas").with(vendedor())).andExpect(status().isOk());
        mockMvc.perform(get("/api/clientes").with(vendedor())).andExpect(status().isOk());
        mockMvc.perform(get("/api/productos").with(vendedor())).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Vendedor · no anula, no emite notas, no edita clientes ni ve pagos o tributario → 403")
    void vendedorSinPermisosDeContabilidad() throws Exception {
        mockMvc.perform(patch("/api/ventas/" + ventaId + "/anular").with(vendedor())).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/notas").with(vendedor())).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/clientes/1").with(vendedor()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"documento\":\"10203040\",\"nombre\":\"X\"}")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/pagos").with(vendedor())).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/tributario/resumen-mensual?anio=2026&mes=11").with(vendedor())).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/personal").with(vendedor())).andExpect(status().isForbidden());
    }

    // ---------- Inventario: Almacén mueve el stock; quien vende solo lo consulta ----------

    private static org.springframework.test.web.servlet.request.RequestPostProcessor almacen() {
        return org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                .user("almacen.prueba").roles("ALMACEN");
    }

    private Long productoConStock() {
        Producto p = new Producto();
        p.setCodigo("TEC-900");
        p.setDescripcion("Teclado USB");
        p.setValorUnitario(new BigDecimal("45.00"));
        return productoRepository.save(p).getId();
    }

    private static String ingreso(Long productoId) {
        return "{\"operacion\":\"ENTRADA\",\"motivo\":\"SALDO_INICIAL\",\"lineas\":[{\"productoId\":"
                + productoId + ",\"cantidad\":12,\"costoUnitario\":8.50}]}";
    }

    @Test
    @DisplayName("Almacén · registra el inventario inicial y ve las compras para vincular ingresos → 201 / 200")
    void almacenIngresaStock() throws Exception {
        Long id = productoConStock();
        mockMvc.perform(post("/api/inventario/movimientos").with(almacen()).contentType(MediaType.APPLICATION_JSON)
                        .content(ingreso(id)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].motivo").value("SALDO_INICIAL"))
                .andExpect(jsonPath("$[0].saldo").value(12.0))
                .andExpect(jsonPath("$[0].registradoPor").value("almacen.prueba"));
        mockMvc.perform(get("/api/inventario/" + id + "/kardex").with(almacen())).andExpect(status().isOk());
        mockMvc.perform(get("/api/inventario/compras").with(almacen())).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Vendedor · consulta el stock pero no lo mueve ni ve las compras → 200 / 403")
    void vendedorSoloConsultaStock() throws Exception {
        mockMvc.perform(get("/api/inventario").with(vendedor())).andExpect(status().isOk());
        mockMvc.perform(get("/api/inventario/compras").with(vendedor())).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/inventario/movimientos").with(vendedor()).contentType(MediaType.APPLICATION_JSON)
                .content(ingreso(productoConStock()))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("RRHH · no ve el inventario → 403")
    void rrhhSinInventario() throws Exception {
        mockMvc.perform(get("/api/inventario").with(httpBasic("rrhh1", "Rrhh123"))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Contabilidad consulta el módulo contable; vendedor no tiene acceso")
    void matrizContabilidad() throws Exception {
        mockMvc.perform(get("/api/contabilidad/asientos/999")
                        .with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/contabilidad/asientos/999").with(vendedor()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/contabilidad/periodos/2026/3/reabrir")
                        .with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/contabilidad/configuracion/cuentas")
                        .with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/contabilidad/configuracion/diarios")
                        .with(httpBasic("contabilidad1", "Conta123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"TEST\",\"nombre\":\"Prueba\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/contabilidad/eventos").with(vendedor()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("SIRE y parámetros normativos · Contabilidad consulta y concilia, Admin configura y reabre")
    void sireYParametrosMatriz() throws Exception {
        mockMvc.perform(get("/api/tributario/parametros").with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/tributario/parametros").with(httpBasic("contabilidad1", "Conta123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"TEST_PARAM\",\"categoria\":\"TRIBUTARIO\",\"valor\":\"1\",\"tipoDato\":\"NUMERO\",\"descripcion\":\"Prueba\",\"vigenteDesde\":\"2026-01-01\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/tributario/parametros").with(httpBasic("admin", "Admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"TEST_PARAM\",\"categoria\":\"TRIBUTARIO\",\"valor\":\"1\",\"tipoDato\":\"NUMERO\",\"descripcion\":\"Prueba\",\"vigenteDesde\":\"2026-01-01\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/tributario/sire/validar?anio=2026&mes=3").with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/tributario/sire/validar?anio=2026&mes=3").with(vendedor()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/tributario/sire/periodos/2026/3/reabrir").with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Lotes de pago masivo: solo Administración y Contabilidad consultan archivos")
    void lotesPagoMatriz() throws Exception {
        mockMvc.perform(get("/api/pagos/lotes").with(httpBasic("contabilidad1", "Conta123")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/pagos/lotes").with(httpBasic("rrhh1", "Rrhh123")))
                .andExpect(status().isForbidden());
    }
}
