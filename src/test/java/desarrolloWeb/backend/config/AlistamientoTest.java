package desarrolloWeb.backend.config;

import desarrolloWeb.backend.entity.Cliente;
import desarrolloWeb.backend.entity.Producto;
import desarrolloWeb.backend.entity.TipoDocumento;
import desarrolloWeb.backend.repository.ClienteRepository;
import desarrolloWeb.backend.repository.ProductoRepository;
import desarrolloWeb.backend.service.PortalService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/* Alistar un pedido escaneando: suma por código de barras o código interno, rechaza lo ajeno y el exceso */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Alistamiento con escáner")
class AlistamientoTest {

    @Autowired private MockMvc mvc;
    @Autowired private ProductoRepository productoRepository;
    @Autowired private ClienteRepository clienteRepository;

    private String ventaId;

    private Producto producto(String codigo, String barras) {
        Producto p = new Producto();
        p.setCodigo(codigo);
        p.setDescripcion("Producto " + codigo);
        p.setUnidad("NIU");
        p.setValorUnitario(new BigDecimal("10.00"));
        p.setStockMinimo(BigDecimal.ZERO);
        p.setCodigoBarras(barras);
        return productoRepository.save(p);
    }

    @BeforeEach
    void setUp() throws Exception {
        Producto papel = producto("PAP-01", "7751234567890");
        producto("SIL-01", null);
        clienteRepository.save(new Cliente("10203040", "Carlos Mendoza", TipoDocumento.DNI));
        mvc.perform(post("/api/inventario/movimientos").with(httpBasic("admin", "Admin123")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"operacion\":\"ENTRADA\",\"motivo\":\"SALDO_INICIAL\",\"lineas\":[{\"productoId\":" + papel.getId() + ",\"cantidad\":10,\"costoUnitario\":8.50}]}"));
        String r = mvc.perform(post("/api/ventas").with(httpBasic("admin", "Admin123")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentoCliente\":\"10203040\",\"numeroComprobante\":\"B001-700\",\"fecha\":\""
                                + LocalDate.now(PortalService.ZONA) + "\",\"items\":[{\"productoId\":" + papel.getId()
                                + ",\"codigo\":\"PAP-01\",\"descripcion\":\"Papel\",\"unidad\":\"NIU\",\"cantidad\":2,\"valorUnitario\":10}]}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        ventaId = r.replaceAll("^\\{\"id\":(\\d+).*$", "$1");
    }

    private org.springframework.test.web.servlet.ResultActions escanear(String codigo) throws Exception {
        return mvc.perform(post("/api/despachos/" + ventaId + "/escaneos").with(user("almacen.prueba").roles("ALMACEN"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"codigo\":\"" + codigo + "\"}"));
    }

    @Test
    @DisplayName("Escanea por código de barras y por código interno; rechaza lo ajeno y el exceso; listo solo si está completo")
    void alistar() throws Exception {
        escanear("SIL-01").andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("no está en este pedido")));
        escanear("XYZ-999").andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("no reconocido")));
        escanear("7751234567890").andExpect(status().isOk()).andExpect(jsonPath("$.alistado").value(1.0))
                .andExpect(jsonPath("$.despacho.estadoAlistamiento").value("EN_PROCESO"));
        mvc.perform(post("/api/despachos/" + ventaId + "/listo").with(user("almacen.prueba").roles("ALMACEN")))
                .andExpect(status().isConflict());
        escanear("pap-01").andExpect(status().isOk()).andExpect(jsonPath("$.completo").value(true));
        escanear("PAP-01").andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("Ya alistaste")));
        mvc.perform(post("/api/despachos/" + ventaId + "/listo").with(user("almacen.prueba").roles("ALMACEN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estadoAlistamiento").value("LISTO"));
        // Un vendedor ve los despachos pero no puede alistar
        mvc.perform(post("/api/despachos/" + ventaId + "/escaneos").with(user("vende").roles("VENDEDOR"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"codigo\":\"PAP-01\"}")).andExpect(status().isForbidden());
    }
}
