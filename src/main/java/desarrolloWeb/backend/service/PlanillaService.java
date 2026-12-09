package desarrolloWeb.backend.service;

import desarrolloWeb.backend.util.CalculadoraAsistencia;
import desarrolloWeb.backend.entity.Ausencia;
import desarrolloWeb.backend.dto.PlanillaResponse;
import desarrolloWeb.backend.entity.EstadoPlanilla;
import desarrolloWeb.backend.entity.Pago;
import desarrolloWeb.backend.entity.Planilla;
import desarrolloWeb.backend.entity.PlanillaDetalle;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.config.ParametrosPlanilla;
import desarrolloWeb.backend.repository.PagoRepository;
import desarrolloWeb.backend.repository.PlanillaDetalleRepository;
import desarrolloWeb.backend.repository.PlanillaRepository;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import desarrolloWeb.backend.util.CalculadoraPlanilla;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/* RRHH genera la planilla del mes (BORRADOR, se puede regenerar);
   Contabilidad la aprueba y se crea un pago pendiente por trabajador en el módulo de Pagos. */
@Service
public class PlanillaService {

    private static final Locale ES_PE = Locale.forLanguageTag("es-PE");

    private final PlanillaRepository planillaRepository;
    private final TrabajadorRepository trabajadorRepository;
    private final PagoRepository pagoRepository;
    private final PagoService pagoService;
    private final PlanillaDetalleRepository detalleRepository;
    private final ParametrosPlanilla parametros;

    private final AsistenciaService asistenciaService;
    private final AusenciaService ausenciaService;
    private final SobretiempoService sobretiempoService;
    private final DescuentoProgramadoService descuentoService;
    private final AcuerdoVacacionalService acuerdoService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private CorreoService correo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private DerechohabienteService derechohabienteService;

    public PlanillaService(PlanillaRepository planillaRepository, TrabajadorRepository trabajadorRepository,
                           PagoRepository pagoRepository, PagoService pagoService,
                           PlanillaDetalleRepository detalleRepository, ParametrosPlanilla parametros,
                           AsistenciaService asistenciaService, AusenciaService ausenciaService,
                           SobretiempoService sobretiempoService, DescuentoProgramadoService descuentoService,
                           AcuerdoVacacionalService acuerdoService) {
        this.sobretiempoService = sobretiempoService;
        this.descuentoService = descuentoService;
        this.acuerdoService = acuerdoService;
        this.asistenciaService = asistenciaService;
        this.ausenciaService = ausenciaService;
        this.detalleRepository = detalleRepository;
        this.parametros = parametros;
        this.planillaRepository = planillaRepository;
        this.trabajadorRepository = trabajadorRepository;
        this.pagoRepository = pagoRepository;
        this.pagoService = pagoService;
    }

    @Transactional(readOnly = true)
    public List<PlanillaResponse> listar() {
        return planillaRepository.findAllByOrderByAnioDescMesDesc().stream()
                .map(p -> toResponse(p, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public PlanillaResponse obtener(Long id) {
        return toResponse(obtenerEntidad(id), true);
    }

    @Transactional
    public PlanillaResponse generar(int anio, int mes, String usuario) {
        return generar(anio, mes, usuario, false);
    }

    /* descontarAsistencia: resta las faltas injustificadas (sueldo × 7 / 180: el día más la parte del descanso
       semanal), los días sin goce (sueldo / 30) y las tardanzas (sueldo / 30 / 8 / 60 por minuto). Los días con
       vacaciones, descanso médico, licencias o permiso con goce se pagan.
       Siempre se suman el sobretiempo y la compensación por reducción de vacaciones, y al final se descuentan las
       retenciones judiciales y los adelantos. */
    @Transactional
    public PlanillaResponse generar(int anio, int mes, String usuario, boolean descontarAsistencia) {
        YearMonth periodo = YearMonth.of(anio, mes);
        if (periodo.isAfter(YearMonth.now())) {
            throw new ReglaNegocioException("No se puede generar la planilla de un mes futuro");
        }

        planillaRepository.findByAnioAndMes(anio, mes).ifPresent(existente -> {
            if (existente.getEstado() == EstadoPlanilla.APROBADA) {
                throw new ReglaNegocioException("La planilla de " + nombrePeriodo(periodo)
                        + " ya fue aprobada y no se puede regenerar");
            }
            // Un borrador se reemplaza por el nuevo cálculo
            planillaRepository.delete(existente);
            planillaRepository.flush();
        });

        Planilla planilla = new Planilla();
        planilla.setAnio(anio);
        planilla.setMes(mes);
        planilla.setEstado(EstadoPlanilla.BORRADOR);
        planilla.setFechaGeneracion(LocalDateTime.now());
        planilla.setGeneradaPor(usuario);
        planilla.setDescuentaAsistencia(descontarAsistencia);
        Map<Long, List<Ausencia>> ausencias = descontarAsistencia ? ausenciaService.aprobadasDelMes(periodo) : Map.of();

        for (Trabajador t : trabajadorRepository.findAll()) {
            int dias = CalculadoraPlanilla.diasLaborados(t.getFechaIngreso(), t.getFechaCese(), periodo);
            if (dias > 0 && motivoOmision(t) == null) {
                planilla.agregar(crearDetalle(t, dias, periodo, descontarAsistencia,
                        ausencias.getOrDefault(t.getId(), List.of())));
            }
        }
        if (planilla.getDetalles().isEmpty()) {
            throw new ReglaNegocioException("No hay trabajadores con la ficha completa (ingreso, sueldo y sistema de "
                    + "pensiones) en " + nombrePeriodo(periodo));
        }
        planilla.totalizar();
        return toResponse(planillaRepository.save(planilla), true);
    }

    @Transactional
    public PlanillaResponse aprobar(Long id, LocalDate fechaPago, String usuario) {
        Planilla planilla = obtenerParaActualizar(id);
        if (planilla.getEstado() != EstadoPlanilla.BORRADOR) {
            throw new ReglaNegocioException("La planilla ya está aprobada");
        }
        String concepto = "Sueldo " + nombrePeriodo(YearMonth.of(planilla.getAnio(), planilla.getMes()));
        for (PlanillaDetalle d : planilla.getDetalles()) {
            Pago pago = pagoService.registrar(d.getDocumentoIdentidad(), concepto, d.getNeto(), fechaPago);
            d.setPagoId(pago.getId());
            descuentoService.consumir(d.getDescuentosAplicados(), usuario);
        }
        planilla.setEstado(EstadoPlanilla.APROBADA);
        planilla.setFechaAprobacion(LocalDateTime.now());
        planilla.setAprobadaPor(usuario);
        planilla.setFechaPago(fechaPago);
        if (correo != null) {
            for (PlanillaDetalle d : planilla.getDetalles()) {
                trabajadorRepository.findById(d.getTrabajadorId()).ifPresent(t -> correo.enviar(t.getCorreo(),
                        "Tu boleta de " + concepto.substring(7) + " está lista",
                        "Hola " + t.getNombres() + ":\n\nSe aprobó la planilla. Neto a pagar: S/ " + d.getNeto()
                                + "\nFecha de pago: " + fechaPago + "\nPuedes ver tu boleta en Mi espacio > Mis boletas."));
            }
        }
        return toResponse(planillaRepository.save(planilla), true);
    }

    @Transactional
    public void eliminar(Long id) {
        Planilla planilla = obtenerParaActualizar(id);
        if (planilla.getEstado() == EstadoPlanilla.APROBADA) {
            throw new ReglaNegocioException("Una planilla aprobada no se puede eliminar: ya generó los pagos");
        }
        planillaRepository.delete(planilla);
    }

    private Planilla obtenerEntidad(Long id) {
        return planillaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la planilla " + id));
    }

    /* Bloquea la fila hasta terminar la transacción: aprobar o eliminar no pueden pisarse entre sí */
    private Planilla obtenerParaActualizar(Long id) {
        return planillaRepository.buscarParaActualizar(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la planilla " + id));
    }

    /* null si el trabajador puede entrar en planilla; si no, el dato que le falta */
    private static String motivoOmision(Trabajador t) {
        if (t.getSueldo() == null) {
            return "sin sueldo";
        }
        if (t.getSistemaPension() == null) {
            return "sin sistema de pensiones";
        }
        if ("AFP".equals(t.getSistemaPension()) && !CalculadoraPlanilla.afpValida(t.getAfp())) {
            return "sin AFP registrada";
        }
        return null;
    }

    private PlanillaDetalle crearDetalle(Trabajador t, int dias, YearMonth periodo, boolean descontarAsistencia,
                                         List<Ausencia> ausencias) {
        CalculadoraPlanilla.Parametros p = parametros.vigentes(periodo.atEndOfMonth());
        BigDecimal asignacionFamiliar = derechohabienteService == null ? BigDecimal.ZERO.setScale(2)
                : derechohabienteService.asignacionFamiliar(t.getId(), periodo.atEndOfMonth(), p);
        BigDecimal remuneracionMensual = t.getSueldo().add(asignacionFamiliar);
        int faltas = 0;
        int sinGoce = 0;
        int minutosTarde = 0;
        BigDecimal descInasistencias = BigDecimal.ZERO.setScale(2);
        BigDecimal descTardanzas = BigDecimal.ZERO.setScale(2);
        if (descontarAsistencia) {
            CalculadoraAsistencia.Resultado asistencia = asistenciaService.asistenciaDe(t, periodo);
            LocalDate desde = t.getFechaIngreso().isAfter(periodo.atDay(1)) ? t.getFechaIngreso() : periodo.atDay(1);
            LocalDate hasta = t.getFechaCese() != null && t.getFechaCese().isBefore(periodo.atEndOfMonth())
                    ? t.getFechaCese() : periodo.atEndOfMonth();
            faltas = asistencia.faltas();
            sinGoce = AusenciaService.diasSinGoce(ausencias, periodo, desde, hasta);
            minutosTarde = asistencia.minutosTardanza();
            // Nunca se descuenta más de lo que se paga en el mes
            int faltasDesc = Math.min(dias, faltas);
            int sinGoceDesc = Math.min(dias - faltasDesc, sinGoce);
            BigDecimal pagable = CalculadoraPlanilla.descuentoDias(remuneracionMensual, dias);
            descInasistencias = CalculadoraPlanilla.descuentoFaltas(remuneracionMensual, faltasDesc,
                            t.getDiasPorSemana() == null ? 5 : t.getDiasPorSemana())
                    .add(CalculadoraPlanilla.descuentoDias(remuneracionMensual, sinGoceDesc)).min(pagable);
            descTardanzas = CalculadoraPlanilla.descuentoTardanza(remuneracionMensual, minutosTarde)
                    .min(pagable.subtract(descInasistencias));
        }
        CalculadoraPlanilla.Sobretiempo sobretiempo = CalculadoraPlanilla.sobretiempo(remuneracionMensual,
                sobretiempoService.horasDelMes(t.getId(), periodo));
        BigDecimal compensacion = acuerdoService.compensacionDelMes(t.getId(), periodo).setScale(2);
        CalculadoraPlanilla.Calculo base = CalculadoraPlanilla.calcular(remuneracionMensual, dias, t.getSistemaPension(),
                t.getAfp(), t.getTipoComisionAfp(), p, descInasistencias.add(descTardanzas), sobretiempo.total().add(compensacion));

        // Renta de 5ta: se proyecta el año con lo ya pagado en planillas aprobadas de meses anteriores
        List<PlanillaDetalle> anteriores = detalleRepository.buscarAnterioresDelAnio(
                t.getId(), periodo.getYear(), periodo.getMonthValue(), EstadoPlanilla.APROBADA);
        BigDecimal percibido = anteriores.stream().map(PlanillaDetalle::getRemuneracionBruta)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<Integer, BigDecimal> retenido = anteriores.stream().collect(Collectors.toMap(
                d -> d.getPlanilla().getMes(), PlanillaDetalle::getRentaQuinta, BigDecimal::add));
        BigDecimal renta = CalculadoraPlanilla.retencionQuinta(periodo.getMonthValue(), base.remuneracionBruta(),
                remuneracionMensual, percibido, retenido, p);
        CalculadoraPlanilla.Calculo c = base.conRentaQuinta(renta);
        DescuentoProgramadoService.Aplicacion programados = descuentoService.aplicar(t.getId(), periodo, c.neto());
        PlanillaDetalle d = new PlanillaDetalle();
        d.setTrabajadorId(t.getId());
        d.setNombres(t.getNombres());
        d.setDocumentoIdentidad(t.getDocumentoIdentidad());
        d.setCargo(t.getCargo());
        d.setArea(t.getArea());
        d.setFechaIngreso(t.getFechaIngreso());
        d.setSueldoBase(t.getSueldo());
        d.setAsignacionFamiliar(dias >= CalculadoraPlanilla.DIAS_MES ? asignacionFamiliar
                : asignacionFamiliar.multiply(BigDecimal.valueOf(dias)).divide(BigDecimal.valueOf(CalculadoraPlanilla.DIAS_MES), 2, java.math.RoundingMode.HALF_UP));
        d.setDiasLaborados(c.diasLaborados());
        d.setRemuneracionBruta(c.remuneracionBruta());
        d.setSistemaPension(t.getSistemaPension());
        d.setAfp(t.getAfp());
        d.setTasaPension(c.tasaPension());
        d.setDescuentoPension(c.descuentoPension());
        d.setEssalud(c.essalud());
        d.setRentaQuinta(c.rentaQuinta());
        d.setNeto(c.neto().subtract(programados.retencionJudicial()).subtract(programados.adelantos()));
        d.setHorasSobretiempo(sobretiempo.horas());
        d.setSobretiempo25(sobretiempo.pago25());
        d.setSobretiempo35(sobretiempo.pago35());
        d.setCompensacionVacacional(compensacion);
        d.setRetencionJudicial(programados.retencionJudicial());
        d.setDescuentoAdelantos(programados.adelantos());
        d.getDescuentosAplicados().addAll(programados.aplicados());
        d.setFaltas(faltas);
        d.setDiasSinGoce(sinGoce);
        d.setMinutosTardanza(minutosTarde);
        d.setDescuentoInasistencias(descInasistencias);
        d.setDescuentoTardanzas(descTardanzas);
        return d;
    }

    private PlanillaResponse toResponse(Planilla p, boolean completo) {
        List<Long> idsPago = p.getDetalles().stream().map(PlanillaDetalle::getPagoId).filter(Objects::nonNull).toList();
        Map<Long, String> estadoPagos = idsPago.isEmpty() ? Map.of()
                : pagoRepository.findAllById(idsPago).stream().collect(Collectors.toMap(Pago::getId, Pago::getEstado));
        int pagados = (int) estadoPagos.values().stream().filter("PAGADO"::equals).count();

        List<PlanillaResponse.Detalle> detalles = !completo ? List.of() : p.getDetalles().stream()
                .map(d -> PlanillaResponse.Detalle.de(d, d.getPagoId() == null ? null : estadoPagos.get(d.getPagoId())))
                .toList();

        return new PlanillaResponse(p.getId(), p.getAnio(), p.getMes(), p.getEstado(), p.getFechaGeneracion(),
                p.getGeneradaPor(), p.getFechaAprobacion(), p.getAprobadaPor(), p.getFechaPago(), p.getTotalBruto(),
                p.getTotalDescuentos(), p.getTotalNeto(), p.getTotalEssalud(), p.getDetalles().size(), pagados,
                detalles, completo && p.getEstado() == EstadoPlanilla.BORRADOR ? omitidos(p) : List.of(),
                p.isDescuentaAsistencia());
    }

    /* Trabajadores que estuvieron en el periodo pero quedaron fuera por ficha incompleta */
    private List<String> omitidos(Planilla p) {
        YearMonth periodo = YearMonth.of(p.getAnio(), p.getMes());
        Map<Long, PlanillaDetalle> incluidos = p.getDetalles().stream()
                .collect(Collectors.toMap(PlanillaDetalle::getTrabajadorId, Function.identity()));
        List<String> lista = new ArrayList<>();
        for (Trabajador t : trabajadorRepository.findAll()) {
            if (incluidos.containsKey(t.getId())) {
                continue;
            }
            if (t.getFechaIngreso() == null && t.estaActivo()) {
                lista.add(t.getNombres() + ": sin fecha de ingreso");
            } else if (CalculadoraPlanilla.diasLaborados(t.getFechaIngreso(), t.getFechaCese(), periodo) > 0) {
                String motivo = motivoOmision(t);
                if (motivo != null) {
                    lista.add(t.getNombres() + ": " + motivo);
                }
            }
        }
        return lista;
    }

    static String nombrePeriodo(YearMonth periodo) {
        return periodo.getMonth().getDisplayName(TextStyle.FULL, ES_PE) + " " + periodo.getYear();
    }
}
