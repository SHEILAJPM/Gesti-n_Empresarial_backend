package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.SedeRequest;
import desarrolloWeb.backend.dto.SedeResponse;
import desarrolloWeb.backend.entity.Sede;
import desarrolloWeb.backend.repository.SedeRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.Optional;

/* La sede activa es el punto desde el que se mide la distancia al marcar asistencia */
@Service
public class SedeService {

    private final SedeRepository sedeRepository;

    public SedeService(SedeRepository sedeRepository) {
        this.sedeRepository = sedeRepository;
    }

    @Transactional(readOnly = true)
    public Optional<Sede> activa() {
        return sedeRepository.findFirstByActivaTrueOrderByIdAsc();
    }

    @Transactional(readOnly = true)
    public Optional<SedeResponse> obtener() {
        return activa().map(SedeResponse::de);
    }

    /* Todas las sedes (activas primero) */
    @Transactional(readOnly = true)
    public java.util.List<SedeResponse> listar() {
        return sedeRepository.findAllByOrderByIdAsc().stream()
                .sorted(java.util.Comparator.comparing((Sede s) -> !s.isActiva()))
                .map(SedeResponse::de).toList();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public SedeResponse crear(SedeRequest datos) {
        return SedeResponse.de(sedeRepository.save(aplicar(new Sede(), datos)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public SedeResponse actualizar(Long id, SedeRequest datos) {
        Sede sede = sedeRepository.findById(id)
                .orElseThrow(() -> new desarrolloWeb.backend.exception.RecursoNoEncontradoException("No existe la sede " + id));
        return SedeResponse.de(aplicar(sede, datos));
    }

    /* Desactivar una sede: sus trabajadores pasan a marcar en la más cercana. Siempre queda al menos una activa. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public SedeResponse cambiarEstado(Long id, boolean activa) {
        Sede sede = sedeRepository.findById(id)
                .orElseThrow(() -> new desarrolloWeb.backend.exception.RecursoNoEncontradoException("No existe la sede " + id));
        if (!activa && sede.isActiva() && sedeRepository.findByActivaTrueOrderByIdAsc().size() <= 1) {
            throw new desarrolloWeb.backend.exception.ReglaNegocioException("Debe quedar al menos una sede activa para marcar asistencia");
        }
        sede.setActiva(activa);
        return SedeResponse.de(sede);
    }

    @Transactional(readOnly = true)
    public Optional<Sede> porId(Long id) {
        return id == null ? Optional.empty() : sedeRepository.findById(id).filter(Sede::isActiva);
    }

    /* Sede de un trabajador: la asignada (si está activa) o la principal */
    @Transactional(readOnly = true)
    public Optional<Sede> deTrabajador(Long sedeId) {
        return porId(sedeId).or(this::activa);
    }

    /* Sede activa más cercana a un punto (trabajadores sin sede asignada) */
    @Transactional(readOnly = true)
    public Optional<Sede> masCercana(double latitud, double longitud) {
        return sedeRepository.findByActivaTrueOrderByIdAsc().stream()
                .min(java.util.Comparator.comparingDouble(s -> desarrolloWeb.backend.util.Distancia.metros(
                        s.getLatitud().doubleValue(), s.getLongitud().doubleValue(), latitud, longitud)));
    }

    /* Sede principal (la primera activa): la de PUT /api/sede */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public SedeResponse guardar(SedeRequest datos) {
        Sede sede = activa().orElseGet(Sede::new);
        return SedeResponse.de(sedeRepository.save(aplicar(sede, datos)));
    }

    private static Sede aplicar(Sede sede, SedeRequest datos) {
        sede.setNombre(datos.nombre().trim());
        sede.setDireccion(datos.direccion() == null || datos.direccion().isBlank() ? null : datos.direccion().trim());
        sede.setLatitud(datos.latitud());
        sede.setLongitud(datos.longitud());
        sede.setRadioMetros(datos.radioMetros());
        sede.setPrecisionMaxima(datos.precisionMaxima());
        LocalTime entrada = datos.horaEntrada() != null ? datos.horaEntrada() : LocalTime.of(8, 0);
        LocalTime salida = datos.horaSalida() != null ? datos.horaSalida() : LocalTime.of(17, 0);
        if (!salida.isAfter(entrada)) {
            throw new IllegalArgumentException("La hora de salida debe ser posterior a la de entrada");
        }
        sede.setHoraEntrada(entrada);
        sede.setHoraSalida(salida);
        sede.setToleranciaMinutos(datos.toleranciaMinutos() != null ? datos.toleranciaMinutos() : 10);
        if (sede.getId() == null) {
            sede.setActiva(true);
        }
        return sede;
    }
}
