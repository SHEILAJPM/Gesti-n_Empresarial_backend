package desarrolloWeb.backend.service;

import desarrolloWeb.backend.entity.EstadoBaja;
import desarrolloWeb.backend.entity.EstadoSunat;
import desarrolloWeb.backend.repository.VentaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;

/* Reintenta cada cierto tiempo las bajas que quedaron PENDIENTE o en ERROR cuando el proveedor no respondió.
   Cada venta se procesa en su propia transacción (VentaService.reintentarBajaProgramada), así un fallo
   aislado no detiene las demás. Se desactiva en los tests para que no llamen al proveedor solas. */
@Service
public class BajaReintentoService {

    private static final Logger log = LoggerFactory.getLogger(BajaReintentoService.class);

    private final VentaRepository ventaRepository;
    private final VentaService ventaService;
    private final boolean habilitado;

    public BajaReintentoService(VentaRepository ventaRepository, VentaService ventaService,
                                @Value("${facturacion.baja.reintento.habilitado:true}") boolean habilitado) {
        this.ventaRepository = ventaRepository;
        this.ventaService = ventaService;
        this.habilitado = habilitado;
    }

    @Scheduled(cron = "${facturacion.baja.reintento-cron:0 */10 * * * *}", zone = "America/Lima")
    public void reintentarPendientes() {
        if (!habilitado) {
            return;
        }
        List<Long> ids = ventaRepository.idsConBajaVencida(
                List.of(EstadoBaja.PENDIENTE, EstadoBaja.ERROR), EstadoSunat.ACEPTADO,
                java.time.LocalDateTime.now(PortalService.ZONA));
        for (Long id : ids) {
            try {
                ventaService.reintentarBajaProgramada(id);
            } catch (RuntimeException e) {
                log.warn("No se pudo reintentar la baja de la venta {}: {}", id, e.getMessage());
            }
        }
    }
}
