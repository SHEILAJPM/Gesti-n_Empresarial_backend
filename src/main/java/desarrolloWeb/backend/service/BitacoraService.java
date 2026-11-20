package desarrolloWeb.backend.service;

import desarrolloWeb.backend.entity.RegistroBitacora;
import desarrolloWeb.backend.repository.BitacoraRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/* Bitácora de cambios: quién hizo qué y cuándo */
@Service
public class BitacoraService {

    private static final Logger log = LoggerFactory.getLogger(BitacoraService.class);
    static final int LIMITE_MAXIMO = 2000;

    private final BitacoraRepository bitacoraRepository;

    public BitacoraService(BitacoraRepository bitacoraRepository) {
        this.bitacoraRepository = bitacoraRepository;
    }

    /* Nunca rompe la petición que se está registrando: si falla, solo queda en el log */
    public void registrar(String usuario, String metodo, String ruta, int estadoHttp, String ip) {
        try {
            bitacoraRepository.save(new RegistroBitacora(LocalDateTime.now(PortalService.ZONA),
                    recortar(usuario, 50), metodo, recortar(ruta, 200), estadoHttp, recortar(ip, 45)));
        } catch (RuntimeException e) {
            log.warn("No se pudo guardar en la bitácora {} {}: {}", metodo, ruta, e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<RegistroBitacora> buscar(LocalDate desde, LocalDate hasta, String usuario, int limite) {
        if (hasta.isBefore(desde)) {
            throw new IllegalArgumentException("La fecha final no puede ser anterior a la inicial");
        }
        PageRequest pagina = PageRequest.of(0, Math.clamp(limite, 1, LIMITE_MAXIMO));
        LocalDateTime inicio = desde.atStartOfDay();
        LocalDateTime fin = hasta.plusDays(1).atStartOfDay();
        return usuario == null || usuario.isBlank()
                ? bitacoraRepository.buscar(inicio, fin, pagina)
                : bitacoraRepository.buscarPorUsuario(inicio, fin, usuario.trim(), pagina);
    }

    private static String recortar(String texto, int max) {
        return texto == null || texto.length() <= max ? texto : texto.substring(0, max);
    }
}
