package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.CesarTrabajadorRequest;
import desarrolloWeb.backend.dto.TrabajadorRequest;
import desarrolloWeb.backend.dto.TrabajadorResponse;
import desarrolloWeb.backend.config.ParametrosPlanilla;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.DocumentoRepository;
import desarrolloWeb.backend.repository.IntentoMarcacionRepository;
import desarrolloWeb.backend.repository.PlanillaDetalleRepository;
import desarrolloWeb.backend.repository.UsuarioRepository;
import desarrolloWeb.backend.repository.MarcacionRepository;
import desarrolloWeb.backend.repository.PagoRepository;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class PersonalService {

    private final TrabajadorRepository trabajadorRepository;
    private final MarcacionRepository marcacionRepository;
    private final DocumentoRepository documentoRepository;
    private final PagoRepository pagoRepository;
    private final IntentoMarcacionRepository intentoRepository;
    private final PlanillaDetalleRepository planillaDetalleRepository;
    private final UsuarioRepository usuarioRepository;
    private final ParametrosPlanilla parametrosPlanilla;

    @Autowired
    public PersonalService(TrabajadorRepository trabajadorRepository,
                           MarcacionRepository marcacionRepository,
                           DocumentoRepository documentoRepository,
                           PagoRepository pagoRepository,
                           IntentoMarcacionRepository intentoRepository,
                           PlanillaDetalleRepository planillaDetalleRepository,
                           UsuarioRepository usuarioRepository,
                           ParametrosPlanilla parametrosPlanilla) {
        this.intentoRepository = intentoRepository;
        this.planillaDetalleRepository = planillaDetalleRepository;
        this.usuarioRepository = usuarioRepository;
        this.parametrosPlanilla = parametrosPlanilla;
        this.trabajadorRepository = trabajadorRepository;
        this.marcacionRepository = marcacionRepository;
        this.documentoRepository = documentoRepository;
        this.pagoRepository = pagoRepository;
    }

    public PersonalService(TrabajadorRepository trabajadorRepository, MarcacionRepository marcacionRepository,
                           DocumentoRepository documentoRepository, PagoRepository pagoRepository,
                           IntentoMarcacionRepository intentoRepository, PlanillaDetalleRepository planillaDetalleRepository,
                           UsuarioRepository usuarioRepository) {
        this(trabajadorRepository, marcacionRepository, documentoRepository, pagoRepository, intentoRepository,
                planillaDetalleRepository, usuarioRepository, null);
    }

    @Transactional(readOnly = true)
    public List<TrabajadorResponse> listar(String area, String estado) {
        return trabajadorRepository.findAll().stream()
                .filter(t -> area == null || area.isBlank()
                        || (t.getArea() != null && t.getArea().equalsIgnoreCase(area)))
                .filter(t -> estado == null || estado.isBlank()
                        || (t.getEstado() != null && t.getEstado().equalsIgnoreCase(estado)))
                .map(TrabajadorResponse::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TrabajadorResponse> listarPorArea(String area) {
        List<Trabajador> trabajadores = area == null || area.isBlank()
                ? trabajadorRepository.findAll()
                : trabajadorRepository.buscarPorArea(area);
        return trabajadores.stream().map(TrabajadorResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public TrabajadorResponse obtener(Long id) {
        return TrabajadorResponse.de(obtenerEntidad(id));
    }

    public Optional<Trabajador> buscarPorId(Long id) {
        return trabajadorRepository.findById(id);
    }

    public Optional<Trabajador> buscarPorDocumento(String documentoIdentidad) {
        return trabajadorRepository.findByDocumentoIdentidad(documentoIdentidad);
    }

    public java.math.BigDecimal rmvVigente() {
        return parametrosPlanilla == null ? desarrolloWeb.backend.util.CalculadoraPlanilla.Parametros.REFERENCIALES.rmv()
                : parametrosPlanilla.vigentes().rmv();
    }

    @Transactional
    public TrabajadorResponse registrar(TrabajadorRequest datos) {
        validarSueldoMinimo(datos.sueldo());
        if (trabajadorRepository.existsByDocumentoIdentidad(datos.documentoIdentidad())) {
            throw new ReglaNegocioException(
                    "Ya existe un trabajador registrado con el documento " + datos.documentoIdentidad());
        }
        Trabajador nuevo = new Trabajador();
        nuevo.setDocumentoIdentidad(datos.documentoIdentidad());
        copiarFicha(datos, nuevo);
        nuevo.setEstado(Trabajador.ACTIVO);
        return TrabajadorResponse.de(trabajadorRepository.save(nuevo));
    }

    @Transactional
    public TrabajadorResponse actualizar(Long id, TrabajadorRequest datos) {
        validarSueldoMinimo(datos.sueldo());
        Trabajador existente = obtenerEntidad(id);
        if (existente.getFechaCese() != null && datos.fechaIngreso().isAfter(existente.getFechaCese())) {
            throw new ReglaNegocioException("La fecha de ingreso no puede ser posterior a la fecha de cese");
        }
        // El documento de identidad no se modifica
        copiarFicha(datos, existente);
        return TrabajadorResponse.de(trabajadorRepository.save(existente));
    }

    private void validarSueldoMinimo(java.math.BigDecimal sueldo) {
        if (parametrosPlanilla == null) return; // Legacy unit-test constructor.
        java.math.BigDecimal rmv = parametrosPlanilla.vigentes().rmv();
        if (sueldo.compareTo(rmv) < 0) {
            throw new ReglaNegocioException("El sueldo mensual no puede ser menor que la RMV vigente de S/ "
                    + rmv.setScale(2, java.math.RoundingMode.HALF_UP));
        }
    }

    /* Dar de baja: el trabajador deja de poder marcar asistencia, pero su historial se conserva */
    @Transactional
    public TrabajadorResponse cesar(Long id, CesarTrabajadorRequest datos) {
        Trabajador trabajador = obtenerEntidad(id);
        if (!trabajador.estaActivo()) {
            throw new ReglaNegocioException(trabajador.getNombres() + " ya está cesado");
        }
        if (trabajador.getFechaIngreso() != null && datos.fechaCese().isBefore(trabajador.getFechaIngreso())) {
            throw new ReglaNegocioException("La fecha de cese no puede ser anterior a la fecha de ingreso ("
                    + trabajador.getFechaIngreso() + ")");
        }
        trabajador.setEstado(Trabajador.CESADO);
        trabajador.setFechaCese(datos.fechaCese());
        trabajador.setMotivoCese(datos.motivo().trim());
        return TrabajadorResponse.de(trabajadorRepository.save(trabajador));
    }

    @Transactional
    public TrabajadorResponse reactivar(Long id) {
        Trabajador trabajador = obtenerEntidad(id);
        if (trabajador.estaActivo()) {
            throw new ReglaNegocioException(trabajador.getNombres() + " ya está activo");
        }
        trabajador.setEstado(Trabajador.ACTIVO);
        trabajador.setFechaCese(null);
        trabajador.setMotivoCese(null);
        return TrabajadorResponse.de(trabajadorRepository.save(trabajador));
    }

    /* Solo para registros hechos por error: con historial hay que cesarlo */
    @Transactional
    public void eliminar(Long id) {
        Trabajador trabajador = obtenerEntidad(id);
        if (usuarioRepository.existsByTrabajadorId(id)) {
            throw new ReglaNegocioException(trabajador.getNombres()
                    + " tiene una cuenta de usuario vinculada; desvincúlala en Usuarios o dalo de baja en lugar de eliminarlo");
        }
        // Todo lo que guarda historial del trabajador impide borrarlo: se conserva y se da de baja
        if (marcacionRepository.existsByTrabajadorId(id)
                || intentoRepository.existsByTrabajadorId(id)
                || documentoRepository.existsByTrabajadorId(id)
                || pagoRepository.existsByTrabajador_Id(id)
                || planillaDetalleRepository.existsByTrabajadorId(id)) {
            throw new ReglaNegocioException(trabajador.getNombres()
                    + " tiene asistencias, documentos, pagos o planillas registrados; dalo de baja en lugar de eliminarlo");
        }
        trabajadorRepository.delete(trabajador);
    }

    private Trabajador obtenerEntidad(Long id) {
        return trabajadorRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe un trabajador con id " + id));
    }

    private static void copiarFicha(TrabajadorRequest datos, Trabajador destino) {
        destino.setNombres(datos.nombres().trim());
        destino.setCargo(datos.cargo().trim());
        destino.setArea(datos.area().trim());
        destino.setFechaIngreso(datos.fechaIngreso());
        destino.setSueldo(datos.sueldo());
        destino.setFechaNacimiento(datos.fechaNacimiento());
        destino.setTelefono(vacioANulo(datos.telefono()));
        destino.setCorreo(vacioANulo(datos.correo()));
        destino.setDireccion(vacioANulo(datos.direccion()));
        String sistema = vacioANulo(datos.sistemaPension());
        destino.setSistemaPension(sistema);
        // El nombre de la AFP solo aplica si el sistema es AFP
        destino.setAfp("AFP".equals(sistema) ? vacioANulo(datos.afp()) : null);
        destino.setBanco(vacioANulo(datos.banco()));
        destino.setNumeroCuenta(vacioANulo(datos.numeroCuenta()));
        destino.setTipoDocumento(vacioANulo(datos.tipoDocumento()));
        destino.setNacionalidad(vacioANulo(datos.nacionalidad()));
        destino.setRegimenLaboral(vacioANulo(datos.regimenLaboral()));
        destino.setTipoContrato(vacioANulo(datos.tipoContrato()));
        destino.setFinContrato(datos.finContrato());
        destino.setCategoriaOcupacional(vacioANulo(datos.categoriaOcupacional()));
        destino.setCuspp(vacioANulo(datos.cuspp()));
        destino.setTipoComisionAfp("AFP".equals(sistema) ? vacioANulo(datos.tipoComisionAfp()) : null);
        destino.setEps(Boolean.TRUE.equals(datos.eps()));
        destino.setSctr(Boolean.TRUE.equals(datos.sctr()));
        destino.setModalidad(vacioANulo(datos.modalidad()));
        destino.setDiscapacidad(Boolean.TRUE.equals(datos.discapacidad()));
        destino.setTipoCuenta(vacioANulo(datos.tipoCuenta()));
        if ((datos.horaEntrada() == null) != (datos.horaSalida() == null)) {
            throw new IllegalArgumentException("Indica la hora de entrada y la de salida del turno, o deja las dos vacías");
        }
        if (datos.horaEntrada() != null && !datos.horaEntrada().isBefore(datos.horaSalida())) {
            throw new IllegalArgumentException("La hora de entrada del turno debe ser antes que la de salida");
        }
        destino.setHoraEntrada(datos.horaEntrada());
        destino.setHoraSalida(datos.horaSalida());
        destino.setSedeId(datos.sedeId());
        if (datos.diasPorSemana() != null) {
            if (datos.diasPorSemana() != 5 && datos.diasPorSemana() != 6) {
                throw new IllegalArgumentException("La jornada debe ser de 5 o 6 días por semana");
            }
            destino.setDiasPorSemana(datos.diasPorSemana());
        }
    }

    private static String vacioANulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
