package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.SolicitudArcoDtos;
import desarrolloWeb.backend.entity.SolicitudArco;
import desarrolloWeb.backend.repository.SolicitudArcoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

@Service
public class SolicitudArcoService {
    private final SolicitudArcoRepository repository;
    private final SecureRandom random = new SecureRandom();

    public SolicitudArcoService(SolicitudArcoRepository repository) { this.repository = repository; }

    @Transactional
    public SolicitudArcoDtos.Seguimiento crear(SolicitudArcoDtos.CrearRequest request) {
        LocalDate hoy = LocalDate.now(PortalService.ZONA);
        SolicitudArco solicitud = new SolicitudArco();
        solicitud.setCodigoSeguimiento(nuevoCodigo());
        solicitud.setTipoDerecho(request.tipoDerecho());
        solicitud.setTitularTipo(request.titularTipo().trim().toUpperCase());
        solicitud.setTitularDocumento(request.titularDocumento().trim());
        solicitud.setTitularNombre(request.titularNombre().trim());
        solicitud.setCorreoContacto(request.correoContacto() == null ? null : request.correoContacto().trim());
        solicitud.setDetalleSolicitud(request.detalleSolicitud().trim());
        solicitud.setEstado(SolicitudArco.Estado.RECIBIDA);
        solicitud.setFechaSolicitud(hoy);
        int dias = request.tipoDerecho() == SolicitudArco.TipoDerecho.ACCESO ? 20 : 10;
        solicitud.setFechaLimiteRespuesta(sumarDiasHabiles(hoy, dias));
        return SolicitudArcoDtos.Seguimiento.desde(repository.save(solicitud));
    }

    @Transactional(readOnly = true)
    public SolicitudArcoDtos.Seguimiento seguimiento(String codigo) {
        return SolicitudArcoDtos.Seguimiento.desde(repository.findByCodigoSeguimiento(codigo)
                .orElseThrow(() -> new IllegalArgumentException("No se encontró la solicitud ARCO")));
    }

    @Transactional(readOnly = true)
    public List<SolicitudArcoDtos.AdminResponse> listar() {
        return repository.findAllByOrderByFechaSolicitudDescIdDesc().stream()
                .map(SolicitudArcoDtos.AdminResponse::desde).toList();
    }

    @Transactional
    public SolicitudArcoDtos.AdminResponse tramitar(long id, SolicitudArcoDtos.TramitarRequest request, String usuario) {
        if (request.estado() != SolicitudArco.Estado.EN_EVALUACION
                && request.estado() != SolicitudArco.Estado.ATENDIDA
                && request.estado() != SolicitudArco.Estado.DENEGADA) {
            throw new IllegalArgumentException("El estado de tramitación no es válido");
        }
        SolicitudArco solicitud = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("No se encontró la solicitud ARCO"));
        if (solicitud.getEstado() == SolicitudArco.Estado.ATENDIDA || solicitud.getEstado() == SolicitudArco.Estado.DENEGADA) {
            throw new IllegalArgumentException("La solicitud ya fue cerrada");
        }
        solicitud.setEstado(request.estado());
        solicitud.setRespuesta(request.respuesta().trim());
        if (request.estado() == SolicitudArco.Estado.ATENDIDA || request.estado() == SolicitudArco.Estado.DENEGADA) {
            solicitud.setAtendidaPor(usuario);
            solicitud.setAtendidaEn(LocalDateTime.now(PortalService.ZONA));
        }
        return SolicitudArcoDtos.AdminResponse.desde(repository.save(solicitud));
    }

    private String nuevoCodigo() {
        String codigo;
        do { codigo = "ARCO-" + Base64.getUrlEncoder().withoutPadding().encodeToString(random.generateSeed(24)); }
        while (repository.findByCodigoSeguimiento(codigo).isPresent());
        return codigo;
    }

    private static LocalDate sumarDiasHabiles(LocalDate inicio, int dias) {
        LocalDate fecha = inicio;
        int sumados = 0;
        while (sumados < dias) {
            fecha = fecha.plusDays(1);
            if (fecha.getDayOfWeek() != DayOfWeek.SATURDAY && fecha.getDayOfWeek() != DayOfWeek.SUNDAY) sumados++;
        }
        return fecha;
    }
}
