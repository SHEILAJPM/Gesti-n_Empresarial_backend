package desarrolloWeb.backend.service;

import desarrolloWeb.backend.entity.BeneficioPagado;
import desarrolloWeb.backend.entity.Pago;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.BeneficioPagadoRepository;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import desarrolloWeb.backend.util.CalculadoraBeneficios;
import desarrolloWeb.backend.util.CalculadoraBeneficios.Tiempo;
import desarrolloWeb.backend.util.CalculadoraPlanilla;
import desarrolloWeb.backend.config.ParametrosPlanilla;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/* Gratificaciones de julio y diciembre, depósitos de CTS de mayo y noviembre, y liquidación al cese.
   RRHH y Contabilidad ven el cálculo; Contabilidad lo paga y se crean los pagos pendientes en el módulo de Pagos. */
@Service
public class BeneficioService {

    public record Linea(Long trabajadorId, String nombres, String documentoIdentidad, String area, BigDecimal sueldo,
                        int meses, int dias, BigDecimal remuneracionComputable, BigDecimal monto,
                        BigDecimal bonificacion, BigDecimal total, boolean pagado) {
    }

    public record Resultado(String tipo, int anio, int mes, LocalDate desde, LocalDate hasta, LocalDate fechaLimite,
                            List<Linea> lineas, BigDecimal total, int pagados) {
    }

    public record Concepto(String concepto, String calculo, BigDecimal monto) {
    }

    public record Liquidacion(Long trabajadorId, String nombres, String documentoIdentidad, String area,
                              LocalDate fechaIngreso, LocalDate fechaCese, String motivoCese, BigDecimal sueldo,
                              boolean cesado, List<Concepto> conceptos, BigDecimal total, LocalDate fechaLimite,
                              boolean pagado) {
    }

    private static final String[] MESES = {"", "enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto",
            "septiembre", "octubre", "noviembre", "diciembre"};

    private final TrabajadorRepository trabajadorRepository;
    private final BeneficioPagadoRepository pagadoRepository;
    private final PagoService pagoService;
    private final VacacionesService vacacionesService;
    @Autowired(required = false) private DerechohabienteService derechohabienteService;
    @Autowired(required = false) private ParametrosPlanilla parametrosPlanilla;

    public BeneficioService(TrabajadorRepository trabajadorRepository, BeneficioPagadoRepository pagadoRepository,
                            PagoService pagoService, VacacionesService vacacionesService) {
        this.trabajadorRepository = trabajadorRepository;
        this.pagadoRepository = pagadoRepository;
        this.pagoService = pagoService;
        this.vacacionesService = vacacionesService;
    }

    // ---------- Gratificación ----------

    @Transactional(readOnly = true)
    public Resultado gratificacion(int anio, int mes) {
        YearMonth[] semestre = semestre(anio, mes);
        LocalDate fin = semestre[1].atEndOfMonth();
        Set<Long> pagados = pagados(BeneficioPagado.Tipo.GRATIFICACION, anio, mes);
        List<Linea> lineas = new ArrayList<>();
        for (Trabajador t : candidatos()) {
            // Quien cesó antes de terminar el semestre la recibe trunca en su liquidación
            if (t.getFechaCese() != null && t.getFechaCese().isBefore(fin)) continue;
            int meses = CalculadoraBeneficios.mesesCompletos(t.getFechaIngreso(), t.getFechaCese(), semestre[0], semestre[1]);
            if (meses == 0) continue;
            BigDecimal sueldoComputable = sueldoComputable(t, fin);
            BigDecimal grati = CalculadoraBeneficios.gratificacion(sueldoComputable, meses, t.getRegimenLaboral());
            BigDecimal bono = CalculadoraBeneficios.bonificacion(grati);
            lineas.add(new Linea(t.getId(), t.getNombres(), t.getDocumentoIdentidad(), t.getArea(), sueldoComputable, meses, 0,
                    sueldoComputable, grati, bono, grati.add(bono), pagados.contains(t.getId())));
        }
        return resultado("GRATIFICACION", anio, mes, semestre[0].atDay(1), fin, LocalDate.of(anio, mes, 15), lineas);
    }

    @Transactional
    public Resultado pagarGratificacion(int anio, int mes, LocalDate fechaPago, String usuario) {
        Resultado r = gratificacion(anio, mes);
        pagar(BeneficioPagado.Tipo.GRATIFICACION, r, "Gratificación de " + MESES[mes] + " " + anio, fechaPago, usuario);
        return gratificacion(anio, mes);
    }

    // ---------- CTS ----------

    @Transactional(readOnly = true)
    public Resultado cts(int anio, int mes) {
        LocalDate[] periodo = periodoCts(anio, mes);
        // La gratificación que entra en la remuneración computable: diciembre anterior (depósito de mayo) o julio
        YearMonth[] semestreGrati = mes == 5
                ? new YearMonth[]{YearMonth.of(anio - 1, 7), YearMonth.of(anio - 1, 12)}
                : new YearMonth[]{YearMonth.of(anio, 1), YearMonth.of(anio, 6)};
        Set<Long> pagados = pagados(BeneficioPagado.Tipo.CTS, anio, mes);
        List<Linea> lineas = new ArrayList<>();
        for (Trabajador t : candidatos()) {
            if (t.getFechaCese() != null && t.getFechaCese().isBefore(periodo[1])) continue;
            // Con menos de un mes de servicios no corresponde CTS
            if (Period.between(t.getFechaIngreso(), periodo[1].plusDays(1)).toTotalMonths() < 1) continue;
            Tiempo tiempo = CalculadoraBeneficios.tiempo(t.getFechaIngreso(), t.getFechaCese(), periodo[0], periodo[1]);
            if (tiempo.vacio()) continue;
            BigDecimal sueldoComputable = sueldoComputable(t, periodo[1]);
            BigDecimal grati = CalculadoraBeneficios.gratificacion(sueldoComputable, CalculadoraBeneficios.mesesCompletos(
                    t.getFechaIngreso(), t.getFechaCese(), semestreGrati[0], semestreGrati[1]), t.getRegimenLaboral());
            BigDecimal rc = CalculadoraBeneficios.remuneracionCts(sueldoComputable, grati);
            BigDecimal monto = CalculadoraBeneficios.cts(CalculadoraBeneficios.porTiempo(rc, tiempo), t.getRegimenLaboral());
            lineas.add(new Linea(t.getId(), t.getNombres(), t.getDocumentoIdentidad(), t.getArea(), sueldoComputable,
                    tiempo.meses(), tiempo.dias(), rc, monto, BigDecimal.ZERO.setScale(2), monto, pagados.contains(t.getId())));
        }
        return resultado("CTS", anio, mes, periodo[0], periodo[1], LocalDate.of(anio, mes, 15), lineas);
    }

    @Transactional
    public Resultado pagarCts(int anio, int mes, LocalDate fechaPago, String usuario) {
        Resultado r = cts(anio, mes);
        pagar(BeneficioPagado.Tipo.CTS, r, "Depósito CTS " + MESES[mes] + " " + anio, fechaPago, usuario);
        return cts(anio, mes);
    }

    // ---------- Liquidación ----------

    /* fechaCese: si no se indica, la del cese registrado (o hoy, como simulación) */
    @Transactional(readOnly = true)
    public Liquidacion liquidacion(Long trabajadorId, LocalDate fechaCese) {
        Trabajador t = trabajador(trabajadorId);
        if (t.getSueldo() == null || t.getFechaIngreso() == null) {
            throw new ReglaNegocioException("La ficha de " + t.getNombres() + " no tiene sueldo o fecha de ingreso");
        }
        LocalDate cese = fechaCese != null ? fechaCese
                : t.getFechaCese() != null ? t.getFechaCese() : LocalDate.now(PortalService.ZONA);
        if (cese.isBefore(t.getFechaIngreso())) {
            throw new ReglaNegocioException("La fecha de cese no puede ser anterior al ingreso (" + t.getFechaIngreso() + ")");
        }
        BigDecimal sueldo = sueldoComputable(t, cese);
        BigDecimal diario = sueldo.divide(BigDecimal.valueOf(CalculadoraPlanilla.DIAS_MES), 6, java.math.RoundingMode.HALF_UP);
        List<Concepto> conceptos = new ArrayList<>();

        // 1. Vacaciones ganadas y no gozadas (las vencidas, además, con indemnización) y vacaciones truncas
        for (VacacionesService.Periodo p : vacacionesService.resumen(t).periodos()) {
            if (p.desde().isAfter(cese)) continue;
            int pendientes = VacacionesService.diasPorPeriodo(t) - p.reducidos() - p.gozados();
            // El año de servicios no se completó antes del cese: son vacaciones truncas
            VacacionesService.EstadoPeriodo estado = p.derechoDesde().isAfter(cese)
                    ? VacacionesService.EstadoPeriodo.EN_CURSO : p.estado();
            switch (estado) {
                case DISPONIBLE, POR_VENCER, PROGRAMADO -> {
                    if (pendientes > 0) conceptos.add(new Concepto("Vacaciones no gozadas (periodo " + p.numero() + ")",
                            pendientes + " días × sueldo / 30", dinero(diario.multiply(BigDecimal.valueOf(pendientes)))));
                }
                case VENCIDO -> {
                    if (pendientes > 0) {
                        BigDecimal monto = dinero(diario.multiply(BigDecimal.valueOf(pendientes)));
                        conceptos.add(new Concepto("Vacaciones no gozadas (periodo " + p.numero() + ")",
                                pendientes + " días × sueldo / 30", monto));
                        conceptos.add(new Concepto("Indemnización vacacional (periodo " + p.numero() + ")",
                                "Plazo vencido el " + p.venceEl() + " (D. Leg. 713, art. 23)", monto));
                    }
                }
                case EN_CURSO -> {
                    Tiempo tiempo = CalculadoraBeneficios.tiempo(t.getFechaIngreso(), cese, p.desde(), cese);
                    if (tiempo.meses() >= 1) {
                        BigDecimal truncas = CalculadoraBeneficios.porTiempo(sueldo, tiempo)
                                .multiply(VacacionesService.diasPorPeriodo(t) == 15 ? new BigDecimal("0.5") : BigDecimal.ONE)
                                .subtract(diario.multiply(BigDecimal.valueOf(p.gozados()))).max(BigDecimal.ZERO);
                        conceptos.add(new Concepto("Vacaciones truncas", tiempo.meses() + " meses y " + tiempo.dias()
                                + " días: sueldo / 12 por mes y / 360 por día" + (p.gozados() > 0 ? ", menos "
                                + p.gozados() + " días adelantados" : ""), dinero(truncas)));
                    }
                }
                default -> { }
            }
        }

        // 2. Gratificación trunca del semestre en curso (con la bonificación del 9 %)
        YearMonth mesCese = YearMonth.from(cese);
        YearMonth inicioSemestre = YearMonth.of(cese.getYear(), cese.getMonthValue() <= 6 ? 1 : 7);
        boolean semestrePagado = pagadoRepository.findByTipoAndAnioAndMes(BeneficioPagado.Tipo.GRATIFICACION,
                cese.getYear(), cese.getMonthValue() <= 6 ? 7 : 12).stream().anyMatch(b -> b.getTrabajadorId().equals(t.getId()));
        int mesesGrati = semestrePagado ? 0
                : CalculadoraBeneficios.mesesCompletos(t.getFechaIngreso(), cese, inicioSemestre, mesCese);
        if (mesesGrati > 0) {
            BigDecimal grati = CalculadoraBeneficios.gratificacion(sueldo, mesesGrati, t.getRegimenLaboral());
            conceptos.add(new Concepto("Gratificación trunca", mesesGrati + " meses completos × sueldo / 6", grati));
            conceptos.add(new Concepto("Bonificación extraordinaria", "9 % de la gratificación (Ley 30334)",
                    CalculadoraBeneficios.bonificacion(grati)));
        }

        // 3. CTS trunca desde el último periodo depositado
        LocalDate inicioCts = cese.getMonthValue() >= 11 ? LocalDate.of(cese.getYear(), 11, 1)
                : cese.getMonthValue() >= 5 ? LocalDate.of(cese.getYear(), 5, 1) : LocalDate.of(cese.getYear() - 1, 11, 1);
        Tiempo tiempoCts = CalculadoraBeneficios.tiempo(t.getFechaIngreso(), cese, inicioCts, cese);
        if (!tiempoCts.vacio() && Period.between(t.getFechaIngreso(), cese.plusDays(1)).toTotalMonths() >= 1) {
            YearMonth finUltimoSemestre = inicioSemestre.minusMonths(1);
            int mesesUltima = CalculadoraBeneficios.mesesCompletos(t.getFechaIngreso(), cese,
                    finUltimoSemestre.minusMonths(5), finUltimoSemestre);
            BigDecimal rc = CalculadoraBeneficios.remuneracionCts(sueldo, CalculadoraBeneficios.gratificacion(sueldo, mesesUltima));
            conceptos.add(new Concepto("CTS trunca", tiempoCts.meses() + " meses y " + tiempoCts.dias()
                    + " días desde el " + inicioCts + " (sueldo + 1/6 de gratificación = " + rc + ")",
                    CalculadoraBeneficios.cts(CalculadoraBeneficios.porTiempo(rc, tiempoCts), t.getRegimenLaboral())));
        }

        BigDecimal total = conceptos.stream().map(Concepto::monto).reduce(BigDecimal.ZERO, BigDecimal::add);
        boolean pagado = pagadoRepository.findFirstByTipoAndTrabajadorIdOrderByAnioDescMesDesc(
                BeneficioPagado.Tipo.LIQUIDACION, t.getId()).isPresent();
        // Los beneficios sociales se pagan dentro de las 48 horas del cese
        return new Liquidacion(t.getId(), t.getNombres(), t.getDocumentoIdentidad(), t.getArea(), t.getFechaIngreso(),
                cese, t.getMotivoCese(), sueldo, !t.estaActivo(), conceptos, total, cese.plusDays(2), pagado);
    }

    @Transactional
    public Liquidacion pagarLiquidacion(Long trabajadorId, LocalDate fechaPago, String usuario) {
        Trabajador t = trabajador(trabajadorId);
        if (t.estaActivo()) {
            throw new ReglaNegocioException("Primero registra el cese de " + t.getNombres() + " en su ficha");
        }
        Liquidacion l = liquidacion(trabajadorId, null);
        if (l.pagado()) {
            throw new ReglaNegocioException("La liquidación de " + t.getNombres() + " ya fue pagada");
        }
        if (l.total().signum() <= 0) {
            throw new ReglaNegocioException("No hay beneficios por pagar");
        }
        Pago pago = pagoService.registrar(t.getDocumentoIdentidad(), "Liquidación de beneficios sociales", l.total(), fechaPago);
        guardarPagado(BeneficioPagado.Tipo.LIQUIDACION, l.fechaCese().getYear(), l.fechaCese().getMonthValue(), t.getId(),
                l.total(), l.conceptos().stream().map(c -> c.concepto() + ": " + c.monto()).collect(Collectors.joining("; ")),
                pago.getId(), usuario);
        return liquidacion(trabajadorId, null);
    }

    // ---------- Internos ----------

    private List<Trabajador> candidatos() {
        return trabajadorRepository.findAll().stream()
                .filter(t -> t.getSueldo() != null && t.getFechaIngreso() != null)
                .sorted(Comparator.comparing(Trabajador::getNombres))
                .toList();
    }

    private void pagar(BeneficioPagado.Tipo tipo, Resultado r, String concepto, LocalDate fechaPago, String usuario) {
        if (YearMonth.of(r.anio(), r.mes()).isAfter(YearMonth.now(PortalService.ZONA))) {
            throw new ReglaNegocioException("Todavía no llega el mes de pago");
        }
        int nuevos = 0;
        for (Linea l : r.lineas()) {
            if (l.pagado() || l.total().signum() <= 0) continue;
            Pago pago = pagoService.registrar(l.documentoIdentidad(), concepto, l.total(), fechaPago);
            guardarPagado(tipo, r.anio(), r.mes(), l.trabajadorId(), l.total(),
                    l.meses() + " meses" + (l.dias() > 0 ? " y " + l.dias() + " días" : ""), pago.getId(), usuario);
            nuevos++;
        }
        if (nuevos == 0) {
            throw new ReglaNegocioException("No hay nada pendiente de pago en ese periodo");
        }
    }

    private void guardarPagado(BeneficioPagado.Tipo tipo, int anio, int mes, Long trabajadorId, BigDecimal monto,
                               String detalle, Long pagoId, String usuario) {
        BeneficioPagado b = new BeneficioPagado();
        b.setTipo(tipo);
        b.setAnio(anio);
        b.setMes(mes);
        b.setTrabajadorId(trabajadorId);
        b.setMonto(monto);
        b.setDetalle(detalle.length() > 500 ? detalle.substring(0, 500) : detalle);
        b.setPagoId(pagoId);
        b.setRegistradoPor(usuario);
        b.setRegistradoEn(LocalDateTime.now());
        pagadoRepository.save(b);
    }

    private Set<Long> pagados(BeneficioPagado.Tipo tipo, int anio, int mes) {
        return pagadoRepository.findByTipoAndAnioAndMes(tipo, anio, mes).stream()
                .map(BeneficioPagado::getTrabajadorId).collect(Collectors.toSet());
    }

    private static Resultado resultado(String tipo, int anio, int mes, LocalDate desde, LocalDate hasta,
                                       LocalDate limite, List<Linea> lineas) {
        BigDecimal total = lineas.stream().map(Linea::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        int pagados = (int) lineas.stream().filter(Linea::pagado).count();
        return new Resultado(tipo, anio, mes, desde, hasta, limite, lineas, total, pagados);
    }

    private static YearMonth[] semestre(int anio, int mes) {
        try {
            return CalculadoraBeneficios.semestreGratificacion(anio, mes);
        } catch (IllegalArgumentException e) {
            throw new ReglaNegocioException(e.getMessage());
        }
    }

    private static LocalDate[] periodoCts(int anio, int mes) {
        try {
            return CalculadoraBeneficios.periodoCts(anio, mes);
        } catch (IllegalArgumentException e) {
            throw new ReglaNegocioException(e.getMessage());
        }
    }

    private Trabajador trabajador(Long id) {
        return trabajadorRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el trabajador " + id));
    }

    private BigDecimal sueldoComputable(Trabajador trabajador, LocalDate fecha) {
        if (trabajador == null) return BigDecimal.ZERO;
        if (derechohabienteService == null || parametrosPlanilla == null) return trabajador.getSueldo();
        var parametros = parametrosPlanilla.vigentes(fecha);
        return trabajador.getSueldo().add(derechohabienteService.asignacionFamiliar(trabajador.getId(), fecha, parametros));
    }

    private static BigDecimal dinero(BigDecimal v) {
        return v.setScale(2, java.math.RoundingMode.HALF_UP);
    }
}
