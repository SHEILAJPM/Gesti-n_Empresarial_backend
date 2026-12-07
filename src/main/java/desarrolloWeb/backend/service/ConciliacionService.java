package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.ConciliacionDtos.Candidato;
import desarrolloWeb.backend.dto.ConciliacionDtos.ConciliarRequest;
import desarrolloWeb.backend.dto.ConciliacionDtos.LineaExtracto;
import desarrolloWeb.backend.dto.ConciliacionDtos.MovimientoResponse;
import desarrolloWeb.backend.dto.ConciliacionDtos.ResultadoImportacion;
import desarrolloWeb.backend.dto.ConciliacionDtos.Resumen;
import desarrolloWeb.backend.entity.Cobro;
import desarrolloWeb.backend.entity.MovimientoBancario;
import desarrolloWeb.backend.entity.MovimientoBancario.Tipo;
import desarrolloWeb.backend.entity.Pago;
import desarrolloWeb.backend.evento.EventosContables.ConciliacionContabilizableEvent;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.CobroRepository;
import desarrolloWeb.backend.repository.MovimientoBancarioRepository;
import desarrolloWeb.backend.repository.PagoRepository;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/* Conciliación bancaria: el extracto del banco contra los pagos (cargos) y cobros (abonos) registrados.
   Una línea del banco calza con un pago o cobro del mismo monto exacto, con fecha a ±7 días y que no esté
   ya conciliado. Si hay un único candidato (o uno solo con la misma referencia) se concilia solo. */
@Service
public class ConciliacionService {

    static final int TOLERANCIA_DIAS = 7;

    private final MovimientoBancarioRepository movimientoRepository;
    private final PagoRepository pagoRepository;
    private final CobroRepository cobroRepository;
    @Autowired(required = false)
    private ApplicationEventPublisher eventPublisher;

    public ConciliacionService(MovimientoBancarioRepository movimientoRepository, PagoRepository pagoRepository,
                               CobroRepository cobroRepository) {
        this.movimientoRepository = movimientoRepository;
        this.pagoRepository = pagoRepository;
        this.cobroRepository = cobroRepository;
    }

    @Transactional
    public ResultadoImportacion importar(List<LineaExtracto> lineas, String usuario) {
        int importados = 0;
        int duplicados = 0;
        LocalDateTime ahora = ahora();
        for (LineaExtracto l : lineas) {
            BigDecimal monto = l.monto().setScale(2, RoundingMode.HALF_UP);
            if (monto.signum() == 0) {
                continue;
            }
            String descripcion = l.descripcion().trim();
            // El mismo extracto subido dos veces no duplica movimientos
            if (movimientoRepository.existsByFechaAndMontoAndDescripcion(l.fecha(), monto, descripcion)) {
                duplicados++;
                continue;
            }
            MovimientoBancario m = new MovimientoBancario();
            m.setFecha(l.fecha());
            m.setDescripcion(descripcion);
            m.setReferencia(l.referencia() == null || l.referencia().isBlank() ? null : l.referencia().trim());
            m.setMonto(monto);
            m.setImportadoPor(usuario);
            m.setImportadoEn(ahora);
            movimientoRepository.save(m);
            importados++;
        }
        return new ResultadoImportacion(importados, duplicados, conciliarAutomaticamente(usuario));
    }

    /* Concilia las líneas pendientes que tienen un candidato claro */
    @Transactional
    public int conciliarAutomaticamente(String usuario) {
        int hechos = 0;
        Usados usados = usados();
        for (MovimientoBancario m : movimientoRepository.findByConciliadoTipoIsNull()) {
            List<Candidato> candidatos = candidatos(m, usados);
            List<Candidato> conReferencia = candidatos.stream().filter(Candidato::coincideReferencia).toList();
            Candidato elegido = candidatos.size() == 1 ? candidatos.getFirst()
                    : conReferencia.size() == 1 ? conReferencia.getFirst() : null;
            if (elegido != null) {
                m.conciliar(elegido.tipo(), elegido.id(), "Automático", usuario, ahora());
                usados.marcar(elegido.tipo(), elegido.id());
                hechos++;
            }
        }
        return hechos;
    }

    @Transactional(readOnly = true)
    public List<MovimientoResponse> listar(LocalDate desde, LocalDate hasta) {
        validar(desde, hasta);
        Usados usados = usados();
        Map<Long, Pago> pagos = new HashMap<>();
        pagoRepository.findByEstado("PAGADO").forEach(p -> pagos.put(p.getId(), p));
        Map<Long, Cobro> cobros = new HashMap<>();
        cobroRepository.findAll().forEach(c -> cobros.put(c.getId(), c));
        return movimientoRepository.findByFechaBetweenOrderByFechaAscIdAsc(desde, hasta).stream()
                .map(m -> new MovimientoResponse(m.getId(), m.getFecha(), m.getDescripcion(), m.getReferencia(), m.getMonto(),
                        m.getConciliadoTipo(), m.getConciliadoId(), describir(m, pagos, cobros), m.getConciliadoPor(),
                        m.getConciliadoEn(), m.getNota(), m.conciliado() ? 0 : candidatos(m, usados).size()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Candidato> candidatos(Long id) {
        return candidatos(entidad(id), usados());
    }

    @Transactional
    public MovimientoResponse conciliar(Long id, ConciliarRequest datos, String usuario) {
        MovimientoBancario m = entidad(id);
        if (m.conciliado()) {
            throw new ReglaNegocioException("Esta línea ya está conciliada: deshazla primero");
        }
        if (datos.tipo() == Tipo.MANUAL) {
            if (datos.nota() == null || datos.nota().isBlank()) {
                throw new IllegalArgumentException("Explica qué es este movimiento (p. ej. comisión bancaria, ITF)");
            }
            m.conciliar(Tipo.MANUAL, null, datos.nota().trim(), usuario, ahora());
            if (eventPublisher != null) {
                String subtipo = m.getMonto().signum() >= 0 ? "ABONO_MANUAL" : "CARGO_MANUAL";
                eventPublisher.publishEvent(new ConciliacionContabilizableEvent(m.getId(), subtipo, m.getFecha(),
                        m.getMonto(), m.getDescripcion(), m.getReferencia(), null, usuario));
            }
        } else {
            if (datos.objetoId() == null) {
                throw new IllegalArgumentException("Elige el pago o el cobro");
            }
            Candidato c = candidatos(m, usados()).stream()
                    .filter(x -> x.tipo() == datos.tipo() && x.id().equals(datos.objetoId()))
                    .findFirst()
                    .orElseThrow(() -> new ReglaNegocioException("Ese " + datos.tipo().name().toLowerCase()
                            + " no calza: debe tener el mismo monto, fecha cercana y no estar ya conciliado"));
            m.conciliar(c.tipo(), c.id(), datos.nota() == null || datos.nota().isBlank() ? null : datos.nota().trim(),
                    usuario, ahora());
        }
        return listar(m.getFecha(), m.getFecha()).stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow();
    }

    @Transactional
    public void desconciliar(Long id) {
        entidad(id).desconciliar();
    }

    /* Solo líneas sin conciliar (para corregir un extracto subido por error) */
    @Transactional
    public void eliminar(Long id) {
        MovimientoBancario m = entidad(id);
        if (m.conciliado()) {
            throw new ReglaNegocioException("Deshaz la conciliación antes de eliminar la línea");
        }
        movimientoRepository.delete(m);
    }

    /* Totales del extracto y lo que el sistema tiene como pagado o cobrado pero el banco no muestra */
    @Transactional(readOnly = true)
    public Resumen resumen(LocalDate desde, LocalDate hasta) {
        validar(desde, hasta);
        List<MovimientoBancario> lineas = movimientoRepository.findByFechaBetweenOrderByFechaAscIdAsc(desde, hasta);
        BigDecimal abonos = lineas.stream().map(MovimientoBancario::getMonto).filter(x -> x.signum() > 0).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal cargos = lineas.stream().map(MovimientoBancario::getMonto).filter(x -> x.signum() < 0).reduce(BigDecimal.ZERO, BigDecimal::add);
        int conciliados = (int) lineas.stream().filter(MovimientoBancario::conciliado).count();
        Usados usados = usados();
        List<Candidato> sinBanco = new ArrayList<>();
        for (Pago p : pagoRepository.findByEstado("PAGADO")) {
            LocalDate f = p.getFechaPago() == null ? null : p.getFechaPago().toLocalDate();
            if (f != null && !f.isBefore(desde) && !f.isAfter(hasta) && !usados.pagos().contains(p.getId())) {
                sinBanco.add(candidatoPago(p, f, 0, false));
            }
        }
        for (Cobro c : cobroRepository.findAll()) {
            if (!c.getFecha().isBefore(desde) && !c.getFecha().isAfter(hasta) && !usados.cobros().contains(c.getId())) {
                sinBanco.add(candidatoCobro(c, 0, false));
            }
        }
        sinBanco.sort(Comparator.comparing(Candidato::fecha));
        return new Resumen(abonos, cargos, abonos.add(cargos), conciliados, lineas.size() - conciliados, sinBanco);
    }

    // ---- Internos ----

    private record Usados(Set<Long> pagos, Set<Long> cobros) {
        void marcar(Tipo tipo, Long id) {
            (tipo == Tipo.PAGO ? pagos : cobros).add(id);
        }
    }

    private Usados usados() {
        Set<Long> pagos = movimientoRepository.findByConciliadoTipo(Tipo.PAGO).stream()
                .map(MovimientoBancario::getConciliadoId).collect(Collectors.toCollection(java.util.HashSet::new));
        Set<Long> cobros = movimientoRepository.findByConciliadoTipo(Tipo.COBRO).stream()
                .map(MovimientoBancario::getConciliadoId).collect(Collectors.toCollection(java.util.HashSet::new));
        return new Usados(pagos, cobros);
    }

    private List<Candidato> candidatos(MovimientoBancario m, Usados usados) {
        List<Candidato> lista = new ArrayList<>();
        BigDecimal monto = m.getMonto().abs();
        if (m.getMonto().signum() < 0) {
            for (Pago p : pagoRepository.findByEstado("PAGADO")) {
                if (p.getFechaPago() == null || usados.pagos().contains(p.getId()) || p.getMonto().compareTo(monto) != 0) continue;
                long dias = Math.abs(ChronoUnit.DAYS.between(m.getFecha(), p.getFechaPago().toLocalDate()));
                if (dias <= TOLERANCIA_DIAS) {
                    lista.add(candidatoPago(p, p.getFechaPago().toLocalDate(), dias, coincide(m, String.valueOf(p.getId()), p.getConcepto())));
                }
            }
        } else {
            for (Cobro c : cobroRepository.findAll()) {
                if (usados.cobros().contains(c.getId()) || c.getMonto().compareTo(monto) != 0) continue;
                long dias = Math.abs(ChronoUnit.DAYS.between(m.getFecha(), c.getFecha()));
                if (dias <= TOLERANCIA_DIAS) {
                    lista.add(candidatoCobro(c, dias, coincide(m, c.getReferencia(), c.getVenta().getNumeroComprobante())));
                }
            }
        }
        lista.sort(Comparator.comparing(Candidato::coincideReferencia).reversed().thenComparing(Candidato::diasDiferencia));
        return lista;
    }

    /* La referencia del banco (n.° de operación) aparece en la del cobro o en el concepto, o al revés */
    private static boolean coincide(MovimientoBancario m, String... textos) {
        String banco = ((m.getReferencia() == null ? "" : m.getReferencia()) + " " + m.getDescripcion()).toUpperCase();
        for (String t : textos) {
            if (t != null && t.length() >= 3 && banco.contains(t.toUpperCase())) return true;
            if (t != null && m.getReferencia() != null && m.getReferencia().length() >= 3
                    && t.toUpperCase().contains(m.getReferencia().toUpperCase())) return true;
        }
        return false;
    }

    private static Candidato candidatoPago(Pago p, LocalDate fecha, long dias, boolean ref) {
        String beneficiario = p.getTrabajador() != null ? p.getTrabajador().getNombres()
                : p.getProveedor() != null ? p.getProveedor().getRazonSocial() : "";
        return new Candidato(Tipo.PAGO, p.getId(), fecha, p.getMonto().negate(), "Pago · " + beneficiario + " · " + p.getConcepto(),
                null, dias, ref);
    }

    private static Candidato candidatoCobro(Cobro c, long dias, boolean ref) {
        return new Candidato(Tipo.COBRO, c.getId(), c.getFecha(), c.getMonto(), "Cobro · " + c.getVenta().getNumeroComprobante()
                + " · " + c.getVenta().getCliente().getNombre(), c.getReferencia(), dias, ref);
    }

    private static String describir(MovimientoBancario m, Map<Long, Pago> pagos, Map<Long, Cobro> cobros) {
        if (m.getConciliadoTipo() == null) return null;
        return switch (m.getConciliadoTipo()) {
            case MANUAL -> m.getNota();
            case PAGO -> pagos.containsKey(m.getConciliadoId()) ? candidatoPago(pagos.get(m.getConciliadoId()), null, 0, false).descripcion()
                    : "Pago #" + m.getConciliadoId();
            case COBRO -> cobros.containsKey(m.getConciliadoId()) ? candidatoCobro(cobros.get(m.getConciliadoId()), 0, false).descripcion()
                    : "Cobro #" + m.getConciliadoId();
        };
    }

    private MovimientoBancario entidad(Long id) {
        return movimientoRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("No existe el movimiento " + id));
    }

    private static void validar(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null || hasta.isBefore(desde)) {
            throw new IllegalArgumentException("Indica un periodo válido");
        }
    }

    private static LocalDateTime ahora() {
        return LocalDateTime.now(PortalService.ZONA);
    }
}
