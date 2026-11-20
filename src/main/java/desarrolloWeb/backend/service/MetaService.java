package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.MetaDtos.AvanceVendedor;
import desarrolloWeb.backend.dto.MetaDtos.MetaRequest;
import desarrolloWeb.backend.entity.EstadoVenta;
import desarrolloWeb.backend.entity.MetaVendedor;
import desarrolloWeb.backend.entity.Nota;
import desarrolloWeb.backend.entity.Pago;
import desarrolloWeb.backend.entity.Rol;
import desarrolloWeb.backend.entity.TipoNota;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.entity.Usuario;
import desarrolloWeb.backend.entity.Venta;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.MetaVendedorRepository;
import desarrolloWeb.backend.repository.NotaRepository;
import desarrolloWeb.backend.repository.PagoRepository;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import desarrolloWeb.backend.repository.UsuarioRepository;
import desarrolloWeb.backend.repository.VentaRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/* Metas de venta mensuales y comisiones de los vendedores.
   Lo vendido sale de los comprobantes emitidos por cada usuario (sin IGV), menos las notas de crédito del mes
   sobre sus ventas. La comisión = neto × % y se gana si el avance llega al umbral. Contabilidad la programa como pago. */
@Service
public class MetaService {

    static final String SIN_DATO = "(sin registro)";

    private final MetaVendedorRepository metaRepository;
    private final VentaRepository ventaRepository;
    private final NotaRepository notaRepository;
    private final UsuarioRepository usuarioRepository;
    private final TrabajadorRepository trabajadorRepository;
    private final PagoRepository pagoRepository;
    private final PagoService pagoService;

    public MetaService(MetaVendedorRepository metaRepository, VentaRepository ventaRepository, NotaRepository notaRepository,
                       UsuarioRepository usuarioRepository, TrabajadorRepository trabajadorRepository,
                       PagoRepository pagoRepository, PagoService pagoService) {
        this.metaRepository = metaRepository;
        this.ventaRepository = ventaRepository;
        this.notaRepository = notaRepository;
        this.usuarioRepository = usuarioRepository;
        this.trabajadorRepository = trabajadorRepository;
        this.pagoRepository = pagoRepository;
        this.pagoService = pagoService;
    }

    /* Todos los vendedores del mes: los usuarios VENDEDOR activos, quien haya emitido ventas y quien tenga meta */
    @Transactional(readOnly = true)
    public List<AvanceVendedor> avance(int anio, int mes) {
        YearMonth periodo = periodo(anio, mes);
        List<Venta> ventas = ventaRepository.buscarPorEstadoYPeriodo(EstadoVenta.EMITIDA, periodo.atDay(1), periodo.atEndOfMonth());
        List<Nota> notas = notaRepository.buscarPorPeriodo(periodo.atDay(1), periodo.atEndOfMonth(), EstadoVenta.EMITIDA);
        Map<String, MetaVendedor> metas = metaRepository.findByAnioAndMes(anio, mes).stream()
                .collect(Collectors.toMap(MetaVendedor::getUsuario, Function.identity()));
        TreeSet<String> usuarios = new TreeSet<>(metas.keySet());
        usuarioRepository.findAll().stream().filter(u -> u.getRol() == Rol.VENDEDOR && u.isActivo())
                .forEach(u -> usuarios.add(u.getUsername()));
        ventas.stream().map(Venta::getEmitidaPor).filter(java.util.Objects::nonNull).forEach(usuarios::add);
        List<AvanceVendedor> filas = new ArrayList<>();
        for (String u : usuarios) {
            filas.add(calcular(u, anio, mes, ventas, notas, metas.get(u)));
        }
        filas.sort(Comparator.comparing(AvanceVendedor::neto).reversed());
        return filas;
    }

    /* Los últimos 6 meses del propio vendedor */
    @Transactional(readOnly = true)
    public List<AvanceVendedor> mias(String username) {
        YearMonth actual = YearMonth.now(PortalService.ZONA);
        List<AvanceVendedor> filas = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            YearMonth p = actual.minusMonths(i);
            List<Venta> ventas = ventaRepository.buscarPorEstadoYPeriodo(EstadoVenta.EMITIDA, p.atDay(1), p.atEndOfMonth());
            List<Nota> notas = notaRepository.buscarPorPeriodo(p.atDay(1), p.atEndOfMonth(), EstadoVenta.EMITIDA);
            filas.add(calcular(username, p.getYear(), p.getMonthValue(), ventas, notas,
                    metaRepository.findByUsuarioAndAnioAndMes(username, p.getYear(), p.getMonthValue()).orElse(null)));
        }
        return filas;
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'CONTABILIDAD')")
    @Transactional
    public AvanceVendedor guardar(String usuario, int anio, int mes, MetaRequest datos) {
        periodo(anio, mes);
        if (!usuarioRepository.existsByUsername(usuario)) {
            throw new IllegalArgumentException("No existe el usuario " + usuario);
        }
        MetaVendedor m = metaRepository.findByUsuarioAndAnioAndMes(usuario, anio, mes).orElseGet(MetaVendedor::new);
        if (m.getPagoId() != null) {
            throw new ReglaNegocioException("La comisión de este mes ya se programó como pago: la meta ya no se puede cambiar");
        }
        m.setUsuario(usuario);
        m.setAnio(anio);
        m.setMes(mes);
        m.setMeta(datos.meta().setScale(2, RoundingMode.HALF_UP));
        m.setPorcentajeComision(datos.porcentajeComision().setScale(4, RoundingMode.HALF_UP));
        m.setUmbral(datos.umbral() == null ? BigDecimal.ZERO : datos.umbral().setScale(4, RoundingMode.HALF_UP));
        metaRepository.save(m);
        return avance(anio, mes).stream().filter(a -> a.usuario().equals(usuario)).findFirst().orElseThrow();
    }

    /* Programa el pago de la comisión de un mes ya cerrado al trabajador ligado a la cuenta */
    @PreAuthorize("hasAnyRole('ADMIN', 'CONTABILIDAD')")
    @Transactional
    public AvanceVendedor programarPago(String usuario, int anio, int mes, LocalDate fechaPago) {
        YearMonth periodo = periodo(anio, mes);
        if (!periodo.isBefore(YearMonth.now(PortalService.ZONA))) {
            throw new ReglaNegocioException("La comisión se paga cuando termina el mes");
        }
        AvanceVendedor a = avance(anio, mes).stream().filter(x -> x.usuario().equals(usuario)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No hay datos de " + usuario + " en ese mes"));
        if (a.pagoId() != null) {
            throw new ReglaNegocioException("La comisión de " + usuario + " ya está programada (pago #" + a.pagoId() + ")");
        }
        if (a.comision().signum() <= 0) {
            throw new ReglaNegocioException("No hay comisión que pagar: no llegó al umbral o no tiene porcentaje");
        }
        Trabajador t = ficha(usuario).orElseThrow(() -> new ReglaNegocioException(
                "La cuenta " + usuario + " no está ligada a una ficha de trabajador: vincúlala en Usuarios para poder pagarle"));
        Pago pago = pagoService.registrar(t.getDocumentoIdentidad(),
                "Comisión de ventas " + String.format("%02d/%d", mes, anio), a.comision(), fechaPago);
        MetaVendedor m = metaRepository.findByUsuarioAndAnioAndMes(usuario, anio, mes).orElseThrow();
        m.setPagoId(pago.getId());
        return avance(anio, mes).stream().filter(x -> x.usuario().equals(usuario)).findFirst().orElseThrow();
    }

    private AvanceVendedor calcular(String usuario, int anio, int mes, List<Venta> ventas, List<Nota> notas, MetaVendedor m) {
        List<Venta> suyas = ventas.stream().filter(v -> usuario.equals(v.getEmitidaPor())).toList();
        BigDecimal vendido = suyas.stream().map(Venta::getMontoSinIgv).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal nc = notas.stream()
                .filter(n -> n.getTipo() == TipoNota.CREDITO && usuario.equals(n.getVenta().getEmitidaPor()))
                .map(Nota::getMontoSinIgv).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal neto = vendido.subtract(nc).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal meta = m == null ? BigDecimal.ZERO : m.getMeta();
        BigDecimal pct = m == null ? BigDecimal.ZERO : m.getPorcentajeComision();
        BigDecimal umbral = m == null ? BigDecimal.ZERO : m.getUmbral();
        BigDecimal avance = meta.signum() > 0 ? neto.divide(meta, 4, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        boolean alcanza = umbral.signum() == 0 || (meta.signum() > 0 && avance.compareTo(umbral) >= 0);
        BigDecimal comision = alcanza ? neto.multiply(pct).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2);
        Long pagoId = m == null ? null : m.getPagoId();
        String estadoPago = pagoId == null ? null : pagoRepository.findById(pagoId).map(Pago::getEstado).orElse(null);
        Optional<Trabajador> ficha = ficha(usuario);
        return new AvanceVendedor(usuario, ficha.map(Trabajador::getNombres).orElse(usuario), anio, mes, suyas.size(),
                vendido.setScale(2, RoundingMode.HALF_UP), nc.setScale(2, RoundingMode.HALF_UP), neto, meta, pct, umbral,
                avance, alcanza, comision, pagoId, estadoPago, ficha.isPresent());
    }

    private Optional<Trabajador> ficha(String usuario) {
        return usuarioRepository.findByUsername(usuario).map(Usuario::getTrabajadorId).flatMap(trabajadorRepository::findById);
    }

    private static YearMonth periodo(int anio, int mes) {
        if (mes < 1 || mes > 12 || anio < 2000 || anio > 2100) {
            throw new IllegalArgumentException("Periodo no válido");
        }
        return YearMonth.of(anio, mes);
    }
}
