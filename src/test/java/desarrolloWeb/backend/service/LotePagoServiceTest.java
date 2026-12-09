package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.LotePagoDtos.Canal;
import desarrolloWeb.backend.dto.LotePagoDtos.CrearLoteRequest;
import desarrolloWeb.backend.entity.Pago;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.repository.LotePagoBancarioDetalleRepository;
import desarrolloWeb.backend.repository.LotePagoBancarioRepository;
import desarrolloWeb.backend.repository.PagoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LotePagoServiceTest {
    @Mock private PagoRepository pagos;
    @Mock private LotePagoBancarioRepository lotes;
    @Mock private LotePagoBancarioDetalleRepository detalles;

    @Test
    void generaArchivoDeBilleteraYAsociaElPagoAlLote() {
        Pago pago = new Pago();
        pago.setId(8L);
        pago.setTipoBeneficiario("TRABAJADOR");
        pago.setConcepto("Sueldo octubre");
        pago.setMonto(new BigDecimal("1800.00"));
        pago.setEstado("PENDIENTE_EJECUCION");
        Trabajador trabajador = new Trabajador(4L, "Ana Pérez", "70000004", "Analista", "Ventas", Trabajador.ACTIVO);
        trabajador.setTelefono("987654321");
        trabajador.setBanco("YAPE");
        pago.setTrabajador(trabajador);
        when(pagos.findById(8L)).thenReturn(Optional.of(pago));
        when(detalles.existsByPago_Id(8L)).thenReturn(false);
        when(lotes.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        LotePagoService service = new LotePagoService(pagos, lotes, detalles);
        var respuesta = service.generar(new CrearLoteRequest(Canal.BILLETERA, "Banco A", "001122", 
                LocalDate.of(2026, 12, 15), List.of(8L)), "contabilidad1");

        assertThat(respuesta.contenidoTxt()).contains("telefono_billetera", "987654321", "1800.00", "Sueldo octubre");
        assertThat(respuesta.cantidadPagos()).isEqualTo(1);
        assertThat(respuesta.montoTotal()).isEqualByComparingTo("1800.00");
        verify(detalles).save(any());
    }

    @Test
    void noIncluyePagosPendientesDeAprobacion() {
        Pago pago = new Pago();
        pago.setId(9L);
        pago.setTipoBeneficiario("TRABAJADOR");
        pago.setEstado("PENDIENTE_APROBACION");
        pago.setTrabajador(new Trabajador(5L, "Luis", "70000005", "Analista", "Ventas", Trabajador.ACTIVO));
        when(pagos.findById(9L)).thenReturn(Optional.of(pago));

        LotePagoService service = new LotePagoService(pagos, lotes, detalles);
        assertThatThrownBy(() -> service.generar(new CrearLoteRequest(Canal.BANCO, "Banco A", "001122",
                LocalDate.of(2026, 12, 15), List.of(9L)), "contabilidad1"))
                .isInstanceOf(desarrolloWeb.backend.exception.ReglaNegocioException.class)
                .hasMessageContaining("todavía requiere aprobación");
    }

    @Test
    void noExportaUnaCuentaBancariaIncompleta() {
        Pago pago = new Pago();
        pago.setId(10L);
        pago.setTipoBeneficiario("TRABAJADOR");
        pago.setEstado("PENDIENTE");
        Trabajador trabajador = new Trabajador(6L, "Eva", "70000006", "Analista", "Ventas", Trabajador.ACTIVO);
        trabajador.setBanco("Banco A");
        trabajador.setNumeroCuenta("12345");
        pago.setTrabajador(trabajador);
        when(pagos.findById(10L)).thenReturn(Optional.of(pago));
        when(detalles.existsByPago_Id(10L)).thenReturn(false);

        LotePagoService service = new LotePagoService(pagos, lotes, detalles);
        assertThatThrownBy(() -> service.generar(new CrearLoteRequest(Canal.BANCO, "Banco A", "001122",
                LocalDate.of(2026, 12, 15), List.of(10L)), "contabilidad1"))
                .isInstanceOf(desarrolloWeb.backend.exception.ReglaNegocioException.class)
                .hasMessageContaining("tipo de cuenta");
    }
}
