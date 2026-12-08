package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.CompraRequest;
import desarrolloWeb.backend.dto.CompraResponse;
import desarrolloWeb.backend.entity.Compra;
import desarrolloWeb.backend.entity.Proveedor;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.CompraRepository;
import desarrolloWeb.backend.repository.MovimientoStockRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CompraService")
class CompraServiceTest {

    private static final String RUC = "20123456789";
    private static final LocalDate FECHA = LocalDate.of(2026, 8, 10);

    @Mock
    private CompraRepository compraRepository;
    @Mock
    private MovimientoStockRepository movimientoStockRepository;
    @Mock
    private ProveedorService proveedorService;
    @Mock
    private PagoService pagoService;
    @Mock
    private ConfiguracionTributariaService configuracionService;
    @Mock
    private InventarioService inventarioService;

    @InjectMocks
    private CompraService compraService;

    private Proveedor proveedor;

    @BeforeEach
    void setUp() {
        proveedor = new Proveedor(RUC, "Distribuidora ACME S.A.C.", null);
        proveedor.setId(1L);
        ReflectionTestUtils.setField(compraService, "inventarioService", inventarioService);
    }

    @Test
    @DisplayName("registrar calcula IGV 18.00 y total 118.00 con la tasa vigente y programa el pago")
    void registrarCalculaIgvYProgramaPago() {
        when(proveedorService.buscarPorRuc(RUC)).thenReturn(Optional.of(proveedor));
        when(compraRepository.findByProveedorIdAndNumeroComprobante(1L, "F001-1")).thenReturn(Optional.empty());
        when(configuracionService.obtenerTasaVigente("IGV")).thenReturn(new BigDecimal("0.1800"));
        when(compraRepository.saveAndFlush(any(Compra.class))).thenAnswer(inv -> {
            Compra compra = inv.getArgument(0);
            compra.setId(10L);
            return compra;
        });

        CompraResponse respuesta = compraService.registrar(
                new CompraRequest(RUC, "F001-1", new BigDecimal("100"), FECHA), false);

        assertAll(
                () -> assertEquals(10L, respuesta.id()),
                () -> assertEquals(new BigDecimal("100.00"), respuesta.montoSinIgv()),
                () -> assertEquals(new BigDecimal("18.00"), respuesta.igv()),
                () -> assertEquals(new BigDecimal("118.00"), respuesta.montoTotal()),
                () -> assertEquals(new BigDecimal("0.1800"), respuesta.tasaAplicada())
        );
        verify(pagoService).registrarProveedor(RUC, "Compra F001-1", new BigDecimal("118.00"), FECHA);
    }

    @Test
    @DisplayName("registrar con un RUC que no existe lanza 404 y no guarda nada")
    void registrarConRucInexistente() {
        when(proveedorService.buscarPorRuc(RUC)).thenReturn(Optional.empty());

        RecursoNoEncontradoException error = assertThrows(RecursoNoEncontradoException.class,
                () -> compraService.registrar(new CompraRequest(RUC, "F001-1", BigDecimal.TEN, FECHA), false));

        assertEquals("No existe un proveedor con RUC " + RUC, error.getMessage());
        verify(compraRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("registrar un comprobante repetido del mismo proveedor lanza 409")
    void registrarComprobanteDuplicado() {
        when(proveedorService.buscarPorRuc(RUC)).thenReturn(Optional.of(proveedor));
        when(compraRepository.findByProveedorIdAndNumeroComprobante(1L, "F001-1"))
                .thenReturn(Optional.of(new Compra()));

        ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
                () -> compraService.registrar(new CompraRequest(RUC, "F001-1", BigDecimal.TEN, FECHA), false));

        assertEquals("El proveedor " + RUC + " ya tiene registrada la compra F001-1", error.getMessage());
    }

    @Test
    @DisplayName("simularError lanza la excepción después del INSERT y no programa el pago")
    void simularErrorLanzaDespuesDelSave() {
        when(proveedorService.buscarPorRuc(RUC)).thenReturn(Optional.of(proveedor));
        when(compraRepository.findByProveedorIdAndNumeroComprobante(1L, "F001-9")).thenReturn(Optional.empty());
        when(configuracionService.obtenerTasaVigente("IGV")).thenReturn(new BigDecimal("0.1800"));
        when(compraRepository.saveAndFlush(any(Compra.class))).thenAnswer(inv -> inv.getArgument(0));

        RuntimeException error = assertThrows(RuntimeException.class,
                () -> compraService.registrar(new CompraRequest(RUC, "F001-9", BigDecimal.TEN, FECHA), true));

        assertTrue(error.getMessage().startsWith("ERROR SIMULADO"));
        verify(compraRepository).saveAndFlush(any(Compra.class));
        verify(pagoService, never()).registrarProveedor(anyString(), anyString(), any(BigDecimal.class), any());
    }

    @Test
    @DisplayName("actualizar rechaza sobrescribir una compra y exige anular con reverso")
    void actualizarRechazaSobrescritura() {
        Compra existente = new Compra();
        existente.setId(5L);
        existente.setProveedor(proveedor);
        existente.setTasaAplicada(new BigDecimal("0.1000"));
        when(compraRepository.findById(5L)).thenReturn(Optional.of(existente));
        ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> compraService.actualizar(5L,
                new CompraRequest(RUC, "F001-2", new BigDecimal("200.00"), FECHA)));
        assertTrue(error.getMessage().contains("Anula el registro"));
        verify(compraRepository, never()).save(any());
        verify(configuracionService, never()).obtenerTasaVigente(anyString());
    }

    @Test
    @DisplayName("calcularTotalIgvPeriodo suma el IGV guardado en cada compra")
    void calcularTotalIgvPeriodo() {
        LocalDate desde = LocalDate.of(2026, 8, 1);
        LocalDate hasta = LocalDate.of(2026, 8, 31);
        when(compraRepository.buscarPorPeriodo(desde, hasta))
                .thenReturn(List.of(compraConIgv("18.00"), compraConIgv("36.00")));

        assertEquals(new BigDecimal("54.00"), compraService.calcularTotalIgvPeriodo(desde, hasta));
    }

    @Test
    @DisplayName("un periodo con 'desde' posterior a 'hasta' lanza IllegalArgumentException")
    void periodoInvalido() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> compraService.calcularTotalIgvPeriodo(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 8, 1)));

        assertEquals("La fecha 'desde' no puede ser posterior a 'hasta'", error.getMessage());
    }

    @Test
    @DisplayName("buscarPorId inexistente lanza 404 con mensaje en español")
    void buscarPorIdInexistente() {
        when(compraRepository.findById(99L)).thenReturn(Optional.empty());

        RecursoNoEncontradoException error = assertThrows(RecursoNoEncontradoException.class,
                () -> compraService.buscarPorId(99L));

        assertEquals("No existe una compra con id 99", error.getMessage());
    }

    @Test
    @DisplayName("eliminar conserva la compra y la marca anulada")
    void eliminarCompraExistente() {
        Compra existente = new Compra();
        existente.setProveedor(proveedor);
        existente.setNumeroComprobante("F001-3");
        when(compraRepository.findById(5L)).thenReturn(Optional.of(existente));
        when(movimientoStockRepository.existsByCompraId(5L)).thenReturn(false);

        compraService.eliminar(5L);

        assertTrue(existente.isAnulada());
        assertNull(existente.getNumeroComprobanteActivo());
        verify(compraRepository, never()).delete(any());
    }

    private Compra compraConIgv(String igv) {
        Compra compra = new Compra();
        compra.setProveedor(proveedor);
        compra.setIgv(new BigDecimal(igv));
        return compra;
    }

    @Test
    @DisplayName("una compra con ingreso invoca el reverso de inventario")
    void revierteIngresoAlAlmacen() {
        Compra compra = new Compra();
        compra.setProveedor(proveedor);
        compra.setNumeroComprobante("F001-77");
        when(compraRepository.findById(5L)).thenReturn(Optional.of(compra));
        when(movimientoStockRepository.existsByCompraId(5L)).thenReturn(true);

        compraService.eliminar(5L);

        verify(inventarioService).revertirCompra(compra, desarrolloWeb.backend.util.UsuarioActual.nombre());
        assertTrue(compra.isAnulada());
        verify(compraRepository, never()).delete(any());
    }

    @Test
    @DisplayName("una compra sin movimientos de almacén también se anula con motivo")
    void seAnulaUnaCompraSinIngreso() {
        Compra compra = new Compra();
        compra.setProveedor(proveedor);
        when(compraRepository.findById(6L)).thenReturn(Optional.of(compra));
        when(movimientoStockRepository.existsByCompraId(6L)).thenReturn(false);

        compraService.eliminar(6L);

        assertTrue(compra.isAnulada());
        assertEquals("Anulación registrada por usuario", compra.getMotivoAnulacion());
        verify(compraRepository, never()).delete(any());
    }
}
