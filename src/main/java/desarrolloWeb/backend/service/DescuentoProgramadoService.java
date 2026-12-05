package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.NominaDtos.DescuentoRequest;
import desarrolloWeb.backend.dto.NominaDtos.DescuentoResponse;
import desarrolloWeb.backend.entity.DescuentoAplicado;
import desarrolloWeb.backend.entity.DescuentoProgramado;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.DescuentoProgramadoRepository;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/* Descuentos que se repiten cada mes en la planilla, después de pensión y renta de 5ta (sobre el "neto legal"):
   1. Retenciones judiciales: por alimentos (porcentaje del neto legal, hasta 60 %) y montos fijos ordenados por
      un juez. Entre todas no pasan del 60 % del neto legal.
   2. Adelantos de sueldo: la cuota del mes (o lo que quede del saldo), sin pasar de lo que queda del neto.
   El saldo de un adelanto solo baja cuando Contabilidad aprueba la planilla. */
@Service
public class DescuentoProgramadoService {

    public static final BigDecimal TOPE_JUDICIAL = new BigDecimal("0.60");

    public record Aplicacion(BigDecimal retencionJudicial, BigDecimal adelantos, List<DescuentoAplicado> aplicados) {
    }

    private final DescuentoProgramadoRepository descuentoRepository;
    private final TrabajadorRepository trabajadorRepository;

    public DescuentoProgramadoService(DescuentoProgramadoRepository descuentoRepository,
                                      TrabajadorRepository trabajadorRepository) {
        this.descuentoRepository = descuentoRepository;
        this.trabajadorRepository = trabajadorRepository;
    }

    @Transactional(readOnly = true)
    public List<DescuentoResponse> listar() {
        List<DescuentoProgramado> lista = descuentoRepository.findAllByOrderByRegistradoEnDesc();
        Map<Long, Trabajador> trabajadores = trabajadorRepository.findAllById(
                lista.stream().map(DescuentoProgramado::getTrabajadorId).distinct().toList()).stream()
                .collect(Collectors.toMap(Trabajador::getId, Function.identity()));
        return lista.stream().map(d -> toResponse(d, trabajadores.get(d.getTrabajadorId()))).toList();
    }

    @Transactional
    public DescuentoResponse registrar(DescuentoRequest datos, String usuario) {
        Trabajador t = trabajadorRepository.findById(datos.trabajadorId())
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el trabajador " + datos.trabajadorId()));
        if (!t.estaActivo()) {
            throw new ReglaNegocioException(t.getNombres() + " está cesado: los descuentos van en su liquidación");
        }
        if (datos.hasta() != null && datos.hasta().isBefore(datos.desde())) {
            throw new ReglaNegocioException("El último mes no puede ser anterior al primero");
        }
        DescuentoProgramado d = new DescuentoProgramado();
        d.setTrabajadorId(t.getId());
        d.setTipo(datos.tipo());
        switch (datos.tipo()) {
            case ADELANTO -> {
                if (datos.cuota() == null) throw new ReglaNegocioException("Indica la cuota mensual del adelanto");
                BigDecimal saldo = datos.saldo() == null ? datos.cuota() : datos.saldo();
                if (saldo.compareTo(datos.cuota()) < 0) {
                    throw new ReglaNegocioException("La cuota no puede ser mayor que el monto del adelanto");
                }
                if (t.getSueldo() != null && saldo.compareTo(t.getSueldo().multiply(BigDecimal.valueOf(3))) > 0) {
                    throw new ReglaNegocioException("El adelanto no puede pasar de 3 sueldos");
                }
                d.setCuota(datos.cuota());
                d.setSaldo(saldo);
            }
            case RETENCION_JUDICIAL -> {
                if (datos.cuota() == null) throw new ReglaNegocioException("Indica el monto mensual que ordenó el juez");
                d.setCuota(datos.cuota());
            }
            case RETENCION_ALIMENTOS -> {
                if (datos.porcentaje() == null) {
                    throw new ReglaNegocioException("Indica el porcentaje que ordenó el juez (hasta 60 %)");
                }
                d.setPorcentaje(datos.porcentaje());
            }
        }
        d.setDesde(datos.desde().withDayOfMonth(1));
        d.setHasta(datos.hasta() == null ? null : datos.hasta().withDayOfMonth(1));
        d.setReferencia(datos.referencia().trim());
        d.setRegistradoPor(usuario);
        d.setRegistradoEn(LocalDateTime.now());
        return toResponse(descuentoRepository.save(d), t);
    }

    /* Deja de aplicarse: el juez levantó la retención o se canceló el adelanto */
    @Transactional
    public DescuentoResponse finalizar(Long id, String usuario) {
        DescuentoProgramado d = descuentoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el descuento " + id));
        if (!d.isActivo()) {
            throw new ReglaNegocioException("El descuento ya está finalizado");
        }
        d.setActivo(false);
        d.setFinalizadoPor(usuario);
        d.setFinalizadoEn(LocalDateTime.now());
        return toResponse(d, trabajadorRepository.findById(d.getTrabajadorId()).orElse(null));
    }

    /* Descuentos del trabajador que corresponden a la planilla de ese mes */
    @Transactional(readOnly = true)
    public Aplicacion aplicar(Long trabajadorId, YearMonth periodo, BigDecimal netoLegal) {
        List<DescuentoProgramado> vigentes = descuentoRepository.findByTrabajadorIdAndActivoTrue(trabajadorId).stream()
                .filter(d -> d.vigenteEn(periodo)).toList();
        return calcular(netoLegal, vigentes);
    }

    /* Al aprobar la planilla se rebaja el saldo de los adelantos; uno pagado por completo se finaliza */
    @Transactional
    public void consumir(List<DescuentoAplicado> aplicados, String usuario) {
        for (DescuentoAplicado a : aplicados) {
            if (a.getTipo() != DescuentoProgramado.Tipo.ADELANTO) continue;
            descuentoRepository.findById(a.getDescuentoId()).ifPresent(d -> {
                BigDecimal saldo = d.getSaldo().subtract(a.getMonto()).max(BigDecimal.ZERO);
                d.setSaldo(saldo);
                if (saldo.signum() == 0) {
                    d.setActivo(false);
                    d.setFinalizadoPor(usuario);
                    d.setFinalizadoEn(LocalDateTime.now());
                }
            });
        }
    }

    /* Cálculo puro (se prueba sin base de datos) */
    public static Aplicacion calcular(BigDecimal netoLegal, List<DescuentoProgramado> vigentes) {
        BigDecimal neto = netoLegal.max(BigDecimal.ZERO);
        BigDecimal topeJudicial = neto.multiply(TOPE_JUDICIAL).setScale(2, RoundingMode.DOWN);
        BigDecimal judicial = BigDecimal.ZERO;
        BigDecimal adelantos = BigDecimal.ZERO;
        List<DescuentoAplicado> aplicados = new ArrayList<>();

        // Primero alimentos (tienen prioridad), luego otras retenciones judiciales y al final los adelantos
        List<DescuentoProgramado> orden = vigentes.stream()
                .sorted(Comparator.comparingInt((DescuentoProgramado d) -> d.getTipo() == DescuentoProgramado.Tipo.RETENCION_ALIMENTOS ? 0
                        : d.getTipo() == DescuentoProgramado.Tipo.RETENCION_JUDICIAL ? 1 : 2)
                        .thenComparing(DescuentoProgramado::getDesde))
                .toList();
        for (DescuentoProgramado d : orden) {
            BigDecimal monto;
            if (d.getTipo().judicial()) {
                BigDecimal pedido = d.getTipo() == DescuentoProgramado.Tipo.RETENCION_ALIMENTOS
                        ? neto.multiply(d.getPorcentaje()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                        : d.getCuota();
                monto = pedido.min(topeJudicial.subtract(judicial)).max(BigDecimal.ZERO);
                judicial = judicial.add(monto);
            } else {
                BigDecimal disponible = neto.subtract(judicial).subtract(adelantos);
                monto = d.getCuota().min(d.getSaldo()).min(disponible).max(BigDecimal.ZERO);
                adelantos = adelantos.add(monto);
            }
            if (monto.signum() > 0) {
                aplicados.add(new DescuentoAplicado(d.getId(), d.getTipo(), monto.setScale(2, RoundingMode.HALF_UP)));
            }
        }
        return new Aplicacion(judicial.setScale(2, RoundingMode.HALF_UP), adelantos.setScale(2, RoundingMode.HALF_UP), aplicados);
    }

    private static DescuentoResponse toResponse(DescuentoProgramado d, Trabajador t) {
        return new DescuentoResponse(d.getId(), d.getTrabajadorId(), t == null ? null : t.getNombres(),
                t == null ? null : t.getArea(), d.getTipo(), d.getTipo().texto(), d.getCuota(), d.getPorcentaje(),
                d.getSaldo(), d.getDesde(), d.getHasta(), d.getReferencia(), d.isActivo(), d.getRegistradoPor(),
                d.getRegistradoEn(), d.getFinalizadoPor(), d.getFinalizadoEn());
    }
}
