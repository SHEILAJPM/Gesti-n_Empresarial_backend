package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.ReporteVentasDtos.PorDespachar;
import desarrolloWeb.backend.dto.ReporteVentasDtos.PorProducto;
import desarrolloWeb.backend.dto.ReporteVentasDtos.PorVendedor;
import desarrolloWeb.backend.entity.EstadoVenta;
import desarrolloWeb.backend.entity.Venta;
import desarrolloWeb.backend.entity.VentaItem;
import desarrolloWeb.backend.repository.GuiaRepository;
import desarrolloWeb.backend.repository.VentaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/* Reportes comerciales: ventas por vendedor y por producto, y ventas pendientes de despacho para Almacén */
@Service
public class ReporteVentasService {

    /* Hasta cuántos días atrás se buscan ventas sin guía */
    static final int DIAS_DESPACHO = 60;
    static final String SIN_DATO = "(sin registro)";

    private final VentaRepository ventaRepository;
    private final GuiaRepository guiaRepository;

    public ReporteVentasService(VentaRepository ventaRepository, GuiaRepository guiaRepository) {
        this.ventaRepository = ventaRepository;
        this.guiaRepository = guiaRepository;
    }

    @Transactional(readOnly = true)
    public List<PorVendedor> porVendedor(LocalDate desde, LocalDate hasta) {
        validar(desde, hasta);
        Map<String, List<Venta>> grupos = ventaRepository.buscarPorEstadoYPeriodo(EstadoVenta.EMITIDA, desde, hasta)
                .stream().collect(Collectors.groupingBy(v -> v.getEmitidaPor() == null ? SIN_DATO : v.getEmitidaPor()));
        return grupos.entrySet().stream()
                .map(e -> new PorVendedor(e.getKey(), e.getValue().size(),
                        suma(e.getValue().stream().map(Venta::getMontoSinIgv).toList()),
                        suma(e.getValue().stream().map(Venta::getMontoTotal).toList())))
                .sorted(Comparator.comparing(PorVendedor::total).reversed())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PorProducto> porProducto(LocalDate desde, LocalDate hasta) {
        validar(desde, hasta);
        Map<String, PorProducto> acumulado = new LinkedHashMap<>();
        for (Venta v : ventaRepository.buscarPorEstadoYPeriodo(EstadoVenta.EMITIDA, desde, hasta)) {
            for (VentaItem i : v.getItems()) {
                String clave = i.getCodigo() != null ? i.getCodigo() : i.getDescripcion();
                acumulado.merge(clave,
                        new PorProducto(i.getCodigo(), i.getDescripcion(), i.getUnidad(), i.getCantidad(), i.getValorVenta()),
                        (a, b) -> new PorProducto(a.codigo(), a.descripcion(), a.unidad(),
                                a.cantidad().add(b.cantidad()), a.totalSinIgv().add(b.totalSinIgv())));
            }
        }
        return acumulado.values().stream()
                .sorted(Comparator.comparing(PorProducto::totalSinIgv).reversed())
                .toList();
    }

    /* Ventas emitidas de los últimos 60 días con bienes (no solo servicios) y sin guía */
    @Transactional(readOnly = true)
    public List<PorDespachar> porDespachar() {
        LocalDate hoy = LocalDate.now(PortalService.ZONA);
        Set<Long> conGuia = new HashSet<>(guiaRepository.ventasConGuia());
        return ventaRepository.buscarPorEstadoYPeriodo(EstadoVenta.EMITIDA, hoy.minusDays(DIAS_DESPACHO), hoy).stream()
                .filter(v -> !conGuia.contains(v.getId()))
                .filter(v -> v.getItems().stream().anyMatch(i -> !"ZZ".equals(i.getUnidad()) && !"HUR".equals(i.getUnidad())))
                .sorted(Comparator.comparing(Venta::getFecha).thenComparing(Venta::getId))
                .map(v -> new PorDespachar(v.getId(), v.getNumeroComprobante(), v.getFecha(),
                        v.getCliente().getNombre(), v.getItems().size(), v.getMontoTotal(), v.getEmitidaPor()))
                .toList();
    }

    private static BigDecimal suma(List<BigDecimal> montos) {
        return montos.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static void validar(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null || hasta.isBefore(desde)) {
            throw new IllegalArgumentException("Indica un periodo válido (desde ≤ hasta)");
        }
    }
}
