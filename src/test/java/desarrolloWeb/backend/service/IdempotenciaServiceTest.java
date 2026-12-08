package desarrolloWeb.backend.service;

import desarrolloWeb.backend.entity.SolicitudIdempotente;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.SolicitudIdempotenteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Idempotencia de la emisión")
class IdempotenciaServiceTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 8, 15, 10, 0);
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-08-15T15:00:00Z"),
            ZoneId.of("America/Lima"));

    @Mock
    private SolicitudIdempotenteRepository repository;

    private IdempotenciaService service;

    @BeforeEach
    void preparar() {
        service = new IdempotenciaService(repository, 48, RELOJ);
    }

    private static SolicitudIdempotente solicitud(String huella, Long ventaId, LocalDateTime expira) {
        return new SolicitudIdempotente("clave-1", "admin", huella, ventaId, AHORA.minusHours(1), expira);
    }

    @Test
    @DisplayName("la misma clave y el mismo cuerpo devuelven la venta original")
    void devuelveLaVentaOriginal() {
        when(repository.findByUsuarioAndClave("admin", "clave-1"))
                .thenReturn(Optional.of(solicitud("huella", 7L, AHORA.plusHours(10))));

        assertEquals(Optional.of(7L), service.buscarVenta("clave-1", "admin", "huella"));
    }

    @Test
    @DisplayName("la misma clave con otro cuerpo se rechaza con 409")
    void mismaClaveOtroCuerpoFalla() {
        when(repository.findByUsuarioAndClave("admin", "clave-1"))
                .thenReturn(Optional.of(solicitud("huella", 7L, AHORA.plusHours(10))));

        ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
                () -> service.buscarVenta("clave-1", "admin", "otra-huella"));
        assertTrue(error.getMessage().contains("Idempotency-Key"), error.getMessage());
    }

    @Test
    @DisplayName("una clave de pago no puede reutilizarse para una compra")
    void mismaClaveOtraOperacionFalla() {
        SolicitudIdempotente pago = solicitud("huella", 9L, AHORA.plusHours(10));
        pago.setRecursoTipo("PAGO");
        pago.setRecursoId(9L);
        when(repository.findByUsuarioAndClave("admin", "clave-1")).thenReturn(Optional.of(pago));

        ReglaNegocioException error = assertThrows(ReglaNegocioException.class,
                () -> service.buscarRecurso("clave-1", "admin", "huella", "COMPRA"));

        assertTrue(error.getMessage().contains("otra operación"));
    }

    @Test
    @DisplayName("una clave vencida se descarta y la solicitud se trata como nueva")
    void claveVencidaSeDescarta() {
        SolicitudIdempotente vencida = solicitud("huella", 7L, AHORA.minusMinutes(1));
        when(repository.findByUsuarioAndClave("admin", "clave-1")).thenReturn(Optional.of(vencida));

        assertEquals(Optional.empty(), service.buscarVenta("clave-1", "admin", "huella"));
        verify(repository).delete(vencida);
        // El DELETE debe ejecutarse antes del INSERT de la nueva reserva
        verify(repository).flush();
    }

    @Test
    @DisplayName("una solicitud reclamada pero sin venta todavía se considera en proceso")
    void solicitudEnProcesoFalla() {
        when(repository.findByUsuarioAndClave("admin", "clave-1"))
                .thenReturn(Optional.of(solicitud("huella", null, AHORA.plusHours(10))));

        assertThrows(ReglaNegocioException.class,
                () -> service.buscarVenta("clave-1", "admin", "huella"));
    }

    @Test
    @DisplayName("reclamar reserva la clave con retención de 48 horas y la clave sin espacios")
    void reclamaConRetencion() {
        service.reclamar("  clave-1  ", "admin", "huella");

        ArgumentCaptor<SolicitudIdempotente> captor = ArgumentCaptor.forClass(SolicitudIdempotente.class);
        verify(repository).saveAndFlush(captor.capture());
        SolicitudIdempotente guardada = captor.getValue();
        assertEquals("clave-1", guardada.getClave());
        assertEquals("admin", guardada.getUsuario());
        assertEquals("huella", guardada.getHuella());
        assertEquals("VENTA", guardada.getRecursoTipo());
        assertEquals(null, guardada.getVentaId());
        assertEquals(AHORA, guardada.getCreadaEn());
        assertEquals(AHORA.plusHours(48), guardada.getExpiraEn());
    }

    @Test
    @DisplayName("completar vincula la venta creada con la clave reclamada")
    void completaLaVentaReclamada() {
        SolicitudIdempotente reclamada = solicitud("huella", null, AHORA.plusHours(48));
        when(repository.findByUsuarioAndClave("admin", "clave-1")).thenReturn(Optional.of(reclamada));

        service.completar("clave-1", "admin", 7L);

        assertEquals(7L, reclamada.getVentaId());
        verify(repository).save(reclamada);
    }

    @Test
    @DisplayName("sin usuario autenticado la clave se guarda como anónima")
    void usuarioNuloEsAnonimo() {
        service.reclamar("clave-1", null, "huella");

        ArgumentCaptor<SolicitudIdempotente> captor = ArgumentCaptor.forClass(SolicitudIdempotente.class);
        verify(repository).saveAndFlush(captor.capture());
        assertEquals("anonimo", captor.getValue().getUsuario());
    }

    @Test
    @DisplayName("una clave de más de 100 caracteres se rechaza antes de tocar la base")
    void claveDemasiadoLargaFalla() {
        assertThrows(IllegalArgumentException.class,
                () -> service.buscarVenta("x".repeat(101), "admin", "huella"));
        verify(repository, never()).findByUsuarioAndClave(any(), any());
    }

    @Test
    @DisplayName("la limpieza borra las claves vencidas")
    void limpiezaBorraVencidas() {
        when(repository.borrarExpiradas(AHORA)).thenReturn(3);

        assertEquals(3, service.limpiarExpiradas());
        verify(repository).borrarExpiradas(AHORA);
    }
}
