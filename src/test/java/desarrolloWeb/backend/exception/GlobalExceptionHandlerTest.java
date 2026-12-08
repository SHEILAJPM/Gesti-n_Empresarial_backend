package desarrolloWeb.backend.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GlobalExceptionHandlerTest {

    @Test
    void internalErrorsDoNotExposeExceptionDetails() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        HttpServletRequest request = new MockHttpServletRequest("GET", "/api/test");
        RuntimeException exception = new RuntimeException("jdbc:postgresql://internal/db password=secret");

        ResponseEntity<ErrorResponse> response = handler.manejarInesperado(exception, request);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Ocurri\u00f3 un error interno. Int\u00e9ntelo de nuevo m\u00e1s tarde.", response.getBody().mensaje());
        assertFalse(response.getBody().mensaje().contains("secret"));
        assertEquals("/api/test", response.getBody().path());
    }

    @Test
    void optimisticConflictReturns409WithActionableMessage() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        HttpServletRequest request = new MockHttpServletRequest("PUT", "/api/clientes/1");

        ResponseEntity<ErrorResponse> response = handler.manejarEdicionConcurrente(
                new ObjectOptimisticLockingFailureException("Cliente", 1L), request);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Este registro fue modificado por otra persona. Recarga los datos y vuelve a aplicar tus cambios.",
                response.getBody().mensaje());
    }
}
