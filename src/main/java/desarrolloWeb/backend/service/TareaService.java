package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.TareaDtos.Asignable;
import desarrolloWeb.backend.dto.TareaDtos.EstadoRequest;
import desarrolloWeb.backend.dto.TareaDtos.TareaRequest;
import desarrolloWeb.backend.dto.TareaDtos.TareaResponse;
import desarrolloWeb.backend.entity.Tarea;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.TareaRepository;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/* Tareas: RRHH o un jefe de área las asigna; el trabajador las ve en "Mi espacio", las empieza y las termina */
@Service
public class TareaService {

    private final TareaRepository tareaRepository;
    private final TrabajadorRepository trabajadorRepository;
    private final FichaService fichaService;
    private final Clock reloj = Clock.system(PortalService.ZONA);

    public TareaService(TareaRepository tareaRepository, TrabajadorRepository trabajadorRepository,
                        FichaService fichaService) {
        this.tareaRepository = tareaRepository;
        this.trabajadorRepository = trabajadorRepository;
        this.fichaService = fichaService;
    }

    @Transactional(readOnly = true)
    public List<TareaResponse> listar() {
        return mapear(tareaRepository.findAllByOrderByCreadaEnDesc());
    }

    /* Trabajadores activos, para el selector "Asignar a" */
    @Transactional(readOnly = true)
    public List<Asignable> asignables() {
        return trabajadorRepository.findAll().stream()
                .filter(Trabajador::estaActivo)
                .sorted(Comparator.comparing(Trabajador::getNombres))
                .map(t -> new Asignable(t.getId(), t.getNombres(), t.getCargo(), t.getArea()))
                .toList();
    }

    @Transactional
    public TareaResponse crear(TareaRequest datos, String usuario) {
        Tarea tarea = new Tarea();
        tarea.setCreadaPor(usuario);
        tarea.setCreadaEn(ahora());
        aplicar(tarea, datos);
        return mapear(List.of(tareaRepository.save(tarea))).getFirst();
    }

    @Transactional
    public TareaResponse actualizar(Long id, TareaRequest datos) {
        Tarea tarea = obtener(id);
        if (!tarea.getEstado().abierta()) {
            throw new ReglaNegocioException("La tarea ya está " + texto(tarea.getEstado()) + " y no se puede editar");
        }
        aplicar(tarea, datos);
        return mapear(List.of(tarea)).getFirst();
    }

    @Transactional
    public TareaResponse cancelar(Long id, String usuario) {
        Tarea tarea = obtener(id);
        if (!tarea.getEstado().abierta()) {
            throw new ReglaNegocioException("La tarea ya está " + texto(tarea.getEstado()));
        }
        tarea.setEstado(Tarea.Estado.CANCELADA);
        tarea.setComentario("Cancelada por " + usuario);
        tarea.setActualizadaEn(ahora());
        return mapear(List.of(tarea)).getFirst();
    }

    @Transactional(readOnly = true)
    public List<TareaResponse> misTareas(String username) {
        Trabajador yo = fichaService.de(username);
        return mapear(tareaRepository.findByTrabajadorIdOrderByCreadaEnDesc(yo.getId()));
    }

    /* El trabajador solo mueve sus tareas abiertas hacia adelante: PENDIENTE → EN_PROCESO → HECHA */
    @Transactional
    public TareaResponse cambiarMiEstado(String username, Long id, EstadoRequest datos) {
        Trabajador yo = fichaService.de(username);
        Tarea tarea = obtener(id);
        if (!tarea.getTrabajadorId().equals(yo.getId())) {
            throw new RecursoNoEncontradoException("No tienes una tarea con id " + id);
        }
        if (!tarea.getEstado().abierta()) {
            throw new ReglaNegocioException("La tarea ya está " + texto(tarea.getEstado()));
        }
        if (datos.estado() != Tarea.Estado.EN_PROCESO && datos.estado() != Tarea.Estado.HECHA) {
            throw new IllegalArgumentException("Solo puedes marcarla en proceso o terminada");
        }
        tarea.setEstado(datos.estado());
        if (datos.comentario() != null && !datos.comentario().isBlank()) {
            tarea.setComentario(datos.comentario().trim());
        }
        tarea.setActualizadaEn(ahora());
        if (datos.estado() == Tarea.Estado.HECHA) {
            tarea.setCompletadaEn(ahora());
        }
        return mapear(List.of(tarea)).getFirst();
    }

    private void aplicar(Tarea tarea, TareaRequest datos) {
        Trabajador t = trabajadorRepository.findById(datos.trabajadorId())
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el trabajador " + datos.trabajadorId()));
        if (!t.estaActivo()) {
            throw new ReglaNegocioException(t.getNombres() + " está cesado: no se le pueden asignar tareas");
        }
        if (datos.fechaLimite() != null && tarea.getId() == null && datos.fechaLimite().isBefore(LocalDate.now(reloj))) {
            throw new IllegalArgumentException("La fecha límite no puede estar en el pasado");
        }
        tarea.setTitulo(datos.titulo().trim());
        tarea.setDescripcion(datos.descripcion() == null || datos.descripcion().isBlank() ? null : datos.descripcion().trim());
        tarea.setTrabajadorId(t.getId());
        tarea.setPrioridad(datos.prioridad() == null ? Tarea.Prioridad.MEDIA : datos.prioridad());
        tarea.setFechaLimite(datos.fechaLimite());
        tarea.setActualizadaEn(ahora());
    }

    private Tarea obtener(Long id) {
        return tareaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la tarea " + id));
    }

    private List<TareaResponse> mapear(List<Tarea> tareas) {
        Map<Long, Trabajador> fichas = trabajadorRepository.findAllById(
                        tareas.stream().map(Tarea::getTrabajadorId).distinct().toList())
                .stream().collect(Collectors.toMap(Trabajador::getId, Function.identity()));
        LocalDate hoy = LocalDate.now(reloj);
        return tareas.stream().map(t -> {
            Trabajador f = fichas.get(t.getTrabajadorId());
            boolean vencida = t.getEstado().abierta() && t.getFechaLimite() != null && t.getFechaLimite().isBefore(hoy);
            return new TareaResponse(t.getId(), t.getTitulo(), t.getDescripcion(), t.getTrabajadorId(),
                    f == null ? null : f.getNombres(), f == null ? null : f.getArea(), t.getPrioridad(),
                    t.getFechaLimite(), t.getEstado(), t.getCreadaPor(), t.getCreadaEn(), t.getActualizadaEn(),
                    t.getCompletadaEn(), t.getComentario(), vencida);
        }).toList();
    }

    private LocalDateTime ahora() {
        return LocalDateTime.now(reloj);
    }

    private static String texto(Tarea.Estado estado) {
        return switch (estado) {
            case HECHA -> "terminada";
            case CANCELADA -> "cancelada";
            case EN_PROCESO -> "en proceso";
            case PENDIENTE -> "pendiente";
        };
    }
}
