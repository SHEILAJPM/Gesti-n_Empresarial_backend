package desarrolloWeb.backend.service;

import desarrolloWeb.backend.entity.Derechohabiente;
import desarrolloWeb.backend.repository.DerechohabienteRepository;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import desarrolloWeb.backend.util.CalculadoraPlanilla;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DerechohabienteServiceTest {
    @Test
    void asignacionFamiliarSoloSeIncluyeConSustentoVigenteVerificado() {
        DerechohabienteRepository repository = mock(DerechohabienteRepository.class);
        TrabajadorRepository trabajadores = mock(TrabajadorRepository.class);
        DerechohabienteService service = new DerechohabienteService(repository, trabajadores);
        Derechohabiente dependiente = new Derechohabiente();
        dependiente.setVigente(true);
        dependiente.setGeneraAsignacion(true);
        when(repository.findByTrabajadorIdAndVigenteTrue(7L)).thenReturn(List.of(dependiente));

        assertEquals(new BigDecimal("113.00"), service.asignacionFamiliar(7L, LocalDate.of(2026, 12, 1),
                CalculadoraPlanilla.Parametros.REFERENCIALES));

        dependiente.setGeneraAsignacion(false);
        assertEquals(new BigDecimal("0.00"), service.asignacionFamiliar(7L, LocalDate.of(2026, 12, 1),
                CalculadoraPlanilla.Parametros.REFERENCIALES));
    }
}
