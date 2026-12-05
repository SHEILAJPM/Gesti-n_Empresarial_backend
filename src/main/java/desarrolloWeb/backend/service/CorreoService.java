package desarrolloWeb.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

/* Envía avisos por correo cuando hay un servidor SMTP configurado (MAIL_HOST). Si no lo hay, o el envío falla,
   solo se registra en el log: el aviso sigue en la campana del sistema y la operación nunca se cae por el correo. */
@Service
public class CorreoService {

    private static final Logger log = LoggerFactory.getLogger(CorreoService.class);

    private final ObjectProvider<JavaMailSender> enviador;
    private final String remitente;
    private final String correoRrhh;
    private final String correoAdmin;
    private final boolean configurado;

    public CorreoService(ObjectProvider<JavaMailSender> enviador, @Value("${spring.mail.host:}") String host,
                         @Value("${correo.remitente:}") String remitente,
                         @Value("${correo.rrhh:}") String correoRrhh,
                         @Value("${correo.admin:}") String correoAdmin) {
        this.enviador = enviador;
        this.remitente = remitente;
        this.correoRrhh = correoRrhh;
        this.correoAdmin = correoAdmin;
        this.configurado = host != null && !host.isBlank();
    }

    public boolean activo() {
        return configurado && enviador.getIfAvailable() != null;
    }

    public void aRrhh(String asunto, String texto) {
        enviar(correoRrhh, asunto, texto);
    }

    public void aAdministrador(String asunto, String texto) {
        enviar(correoAdmin, asunto, texto);
    }

    /* En segundo plano: el usuario no espera al servidor de correo */
    public void enviar(String para, String asunto, String texto) {
        JavaMailSender mail = configurado ? enviador.getIfAvailable() : null;
        if (mail == null || para == null || para.isBlank()) {
            log.debug("Correo no enviado (sin SMTP o sin destinatario): {}", asunto);
            return;
        }
        SimpleMailMessage m = new SimpleMailMessage();
        if (remitente != null && !remitente.isBlank()) m.setFrom(remitente);
        m.setTo(para.trim());
        m.setSubject("[Nexo] " + asunto);
        m.setText(texto + "\n\n—\nMensaje automático del sistema de gestión. No respondas a este correo.");
        CompletableFuture.runAsync(() -> {
            try {
                mail.send(m);
            } catch (RuntimeException e) {
                log.warn("No se pudo enviar el correo \"{}\" a {}: {}", asunto, para, e.getMessage());
            }
        });
    }
}
