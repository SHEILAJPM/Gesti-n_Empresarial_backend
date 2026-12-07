package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.DerechohabienteDtos.Request;
import desarrolloWeb.backend.dto.DerechohabienteDtos.Response;
import desarrolloWeb.backend.entity.Derechohabiente;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.DerechohabienteRepository;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import desarrolloWeb.backend.util.CalculadoraPlanilla;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class DerechohabienteService {
    private final DerechohabienteRepository repository;
    private final TrabajadorRepository trabajadorRepository;

    public DerechohabienteService(DerechohabienteRepository repository, TrabajadorRepository trabajadorRepository) {
        this.repository = repository;
        this.trabajadorRepository = trabajadorRepository;
    }

    @PreAuthorize("hasAnyRole('ADMIN','RRHH')")
    @Transactional(readOnly = true)
    public List<Response> listar(Long trabajadorId) {
        validarTrabajador(trabajadorId);
        return repository.findByTrabajadorIdOrderByIdAsc(trabajadorId).stream().map(Response::de).toList();
    }

    @PreAuthorize("hasAnyRole('ADMIN','RRHH')")
    @Transactional
    public Response registrar(Long trabajadorId, Request request) {
        validarTrabajador(trabajadorId);
        if (repository.findByTrabajadorIdOrderByIdAsc(trabajadorId).stream()
                .anyMatch(d -> d.getDocumento().equalsIgnoreCase(request.documento()))) {
            throw new ReglaNegocioException("El documento ya está registrado como derechohabiente de este trabajador");
        }
        Derechohabiente d = new Derechohabiente();
        d.setTrabajadorId(trabajadorId);
        copiar(request, d);
        d.setCreadoEn(LocalDateTime.now(PortalService.ZONA));
        return Response.de(repository.save(d));
    }

    @PreAuthorize("hasAnyRole('ADMIN','RRHH')")
    @Transactional
    public Response actualizar(Long trabajadorId, Long id, Request request) {
        Derechohabiente d = repository.findById(id).filter(x -> x.getTrabajadorId().equals(trabajadorId))
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe ese derechohabiente para el trabajador"));
        repository.findByTrabajadorIdOrderByIdAsc(trabajadorId).stream()
                .filter(x -> !x.getId().equals(id))
                .filter(x -> x.getDocumento().equalsIgnoreCase(request.documento()))
                .findFirst().ifPresent(x -> { throw new ReglaNegocioException("El documento ya está registrado para este trabajador"); });
        copiar(request, d);
        return Response.de(d);
    }

    @PreAuthorize("hasAnyRole('ADMIN','RRHH')")
    @Transactional
    public Response desactivar(Long trabajadorId, Long id) {
        Derechohabiente d = repository.findById(id).filter(x -> x.getTrabajadorId().equals(trabajadorId))
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe ese derechohabiente para el trabajador"));
        d.setVigente(false);
        d.setGeneraAsignacion(false);
        return Response.de(d);
    }

    @Transactional(readOnly = true)
    public BigDecimal asignacionFamiliar(Long trabajadorId, LocalDate fecha,
                                         CalculadoraPlanilla.Parametros parametros) {
        boolean corresponde = repository.findByTrabajadorIdAndVigenteTrue(trabajadorId).stream()
                .anyMatch(Derechohabiente::isGeneraAsignacion);
        return corresponde ? parametros.rmv().multiply(parametros.asignacionFamiliar())
                .setScale(2, java.math.RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2);
    }

    private void validarTrabajador(Long id) {
        if (!trabajadorRepository.existsById(id)) throw new RecursoNoEncontradoException("No existe el trabajador " + id);
    }

    private static void copiar(Request r, Derechohabiente d) {
        d.setNombres(r.nombres().trim());
        d.setTipoDocumento(r.tipoDocumento());
        d.setDocumento(r.documento().trim());
        d.setParentesco(r.parentesco());
        d.setFechaNacimiento(r.fechaNacimiento());
        d.setEstudiante(r.estudiante());
        d.setGeneraAsignacion(r.generaAsignacion());
        d.setVigente(true);
    }
}
