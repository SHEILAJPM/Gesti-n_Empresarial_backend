package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.SolicitudArcoDtos;
import desarrolloWeb.backend.entity.SolicitudArco;
import desarrolloWeb.backend.repository.SolicitudArcoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.DayOfWeek;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SolicitudArcoServiceTest {
    @Mock private SolicitudArcoRepository repository;

    @Test
    void registraAccesoConCodigoAleatorioYPlazoDeVeinteDiasHabiles() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        SolicitudArcoService service = new SolicitudArcoService(repository);
        var resultado = service.crear(new SolicitudArcoDtos.CrearRequest(SolicitudArco.TipoDerecho.ACCESO,
                "DNI", "12345678", "Titular de prueba", "titular@example.pe", "Solicito acceso a mis datos"));

        assertThat(resultado.codigoSeguimiento()).startsWith("ARCO-");
        assertThat(resultado.estado()).isEqualTo(SolicitudArco.Estado.RECIBIDA);
        assertThat(resultado.respuesta()).isNull();
        assertThat(resultado.fechaLimiteRespuesta()).isAfter(resultado.fechaSolicitud());
        assertThat(ChronoUnit.DAYS.between(resultado.fechaSolicitud(), resultado.fechaLimiteRespuesta())).isBetween(20L, 30L);
        assertThat(resultado.fechaLimiteRespuesta().getDayOfWeek()).isNotIn(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY);
        verify(repository).save(any(SolicitudArco.class));
    }

    @Test
    void consultaDeSeguimientoDevuelveSoloElResumenYNoElJsonExportado() {
        SolicitudArco solicitud = new SolicitudArco();
        solicitud.setCodigoSeguimiento("ARCO-codigo-seguro");
        solicitud.setTipoDerecho(SolicitudArco.TipoDerecho.ACCESO);
        solicitud.setEstado(SolicitudArco.Estado.RECIBIDA);
        solicitud.setFechaSolicitud(java.time.LocalDate.of(2026, 12, 1));
        solicitud.setFechaLimiteRespuesta(java.time.LocalDate.of(2026, 12, 29));
        solicitud.setDatosExportadosJson("dato reservado");
        when(repository.findByCodigoSeguimiento("ARCO-codigo-seguro")).thenReturn(Optional.of(solicitud));

        var resultado = new SolicitudArcoService(repository).seguimiento("ARCO-codigo-seguro");
        assertThat(resultado.codigoSeguimiento()).isEqualTo("ARCO-codigo-seguro");
        assertThat(resultado).hasNoNullFieldsOrPropertiesExcept("respuesta");
    }
}
