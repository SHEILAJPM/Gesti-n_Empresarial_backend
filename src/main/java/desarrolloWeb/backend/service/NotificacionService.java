package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.InventarioDtos.EstadoStock;
import desarrolloWeb.backend.dto.InventarioDtos.ProductoStock;
import desarrolloWeb.backend.dto.Notificacion;
import desarrolloWeb.backend.entity.Ausencia;
import desarrolloWeb.backend.entity.EstadoPlanilla;
import desarrolloWeb.backend.entity.Rol;
import desarrolloWeb.backend.entity.Tarea;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.entity.Usuario;
import desarrolloWeb.backend.repository.AusenciaRepository;
import desarrolloWeb.backend.repository.DocumentoRepository;
import desarrolloWeb.backend.repository.IntentoMarcacionRepository;
import desarrolloWeb.backend.repository.PagoRepository;
import desarrolloWeb.backend.repository.PlanillaDetalleRepository;
import desarrolloWeb.backend.repository.PlanillaRepository;
import desarrolloWeb.backend.repository.SolicitudClaveRepository;
import desarrolloWeb.backend.repository.TareaRepository;
import desarrolloWeb.backend.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/* Avisos de cada usuario según su rol. Se calculan al momento con el estado actual: cuando se atiende lo que
   los causa (se renueva el documento, se aprueba la planilla, se termina la tarea), el aviso desaparece solo. */
@Service
public class NotificacionService {

    private static final int DIAS_POR_VENCER = 30;
    private static final int DIAS_NOVEDAD = 7;

    private final UsuarioRepository usuarioRepository;
    private final FichaService fichaService;
    private final DocumentoRepository documentoRepository;
    private final AusenciaRepository ausenciaRepository;
    private final IntentoMarcacionRepository intentoRepository;
    private final PlanillaRepository planillaRepository;
    private final PlanillaDetalleRepository detalleRepository;
    private final PagoRepository pagoRepository;
    private final CobranzaService cobranzaService;
    private final InventarioService inventarioService;
    private final ReporteVentasService reporteVentasService;
    private final TareaRepository tareaRepository;
    private final SolicitudClaveRepository solicitudClaveRepository;
    @org.springframework.beans.factory.annotation.Autowired
    private desarrolloWeb.backend.repository.OrdenCompraRepository ordenCompraRepository;
    @org.springframework.beans.factory.annotation.Autowired
    private desarrolloWeb.backend.repository.MovimientoBancarioRepository movimientoBancarioRepository;

    public NotificacionService(UsuarioRepository usuarioRepository, FichaService fichaService,
                               DocumentoRepository documentoRepository, AusenciaRepository ausenciaRepository,
                               IntentoMarcacionRepository intentoRepository, PlanillaRepository planillaRepository,
                               PlanillaDetalleRepository detalleRepository, PagoRepository pagoRepository,
                               CobranzaService cobranzaService, InventarioService inventarioService,
                               ReporteVentasService reporteVentasService, TareaRepository tareaRepository,
                               SolicitudClaveRepository solicitudClaveRepository) {
        this.usuarioRepository = usuarioRepository;
        this.fichaService = fichaService;
        this.documentoRepository = documentoRepository;
        this.ausenciaRepository = ausenciaRepository;
        this.intentoRepository = intentoRepository;
        this.planillaRepository = planillaRepository;
        this.detalleRepository = detalleRepository;
        this.pagoRepository = pagoRepository;
        this.cobranzaService = cobranzaService;
        this.inventarioService = inventarioService;
        this.reporteVentasService = reporteVentasService;
        this.tareaRepository = tareaRepository;
        this.solicitudClaveRepository = solicitudClaveRepository;
    }

    @Transactional(readOnly = true)
    public List<Notificacion> de(String username) {
        Usuario usuario = usuarioRepository.findByUsername(username).orElse(null);
        if (usuario == null) {
            return List.of();
        }
        Rol rol = usuario.getRol();
        LocalDate hoy = LocalDate.now(PortalService.ZONA);
        LocalDateTime ahora = LocalDateTime.now(PortalService.ZONA);
        List<Notificacion> avisos = new ArrayList<>();

        if (rol == Rol.ADMIN) {
            agregar(avisos, "claves", "alerta", "Pedidos de contraseña",
                    "usuarios olvidaron su contraseña", "/usuarios",
                    solicitudClaveRepository.findByAtendidaEnIsNullOrderBySolicitadaEnAsc().size());
        }

        if (en(rol, Rol.ADMIN, Rol.RRHH)) {
            long vencidos = documentoRepository.findAll().stream()
                    .filter(d -> d.getFechaVencimiento().isBefore(hoy)).count();
            long porVencer = documentoRepository.findAll().stream()
                    .filter(d -> !d.getFechaVencimiento().isBefore(hoy)
                            && !d.getFechaVencimiento().isAfter(hoy.plusDays(DIAS_POR_VENCER))).count();
            agregar(avisos, "docs-vencidos", "peligro", "Documentos vencidos", "requieren renovación",
                    "/documentos", (int) vencidos);
            agregar(avisos, "docs-por-vencer", "alerta", "Documentos por vencer",
                    "en los próximos " + DIAS_POR_VENCER + " días", "/documentos", (int) porVencer);
            agregar(avisos, "ausencias", "alerta", "Solicitudes de ausencia",
                    "vacaciones o permisos por aprobar", "/ausencias",
                    (int) ausenciaRepository.countByEstado(Ausencia.Estado.PENDIENTE));
            long intentosHoy = intentoRepository.findTop200ByOrderByFechaHoraDesc().stream()
                    .filter(i -> i.getFechaHora().toLocalDate().equals(hoy)).count();
            agregar(avisos, "intentos", "info", "Marcaciones rechazadas hoy",
                    "fuera de la sede o con GPS impreciso", "/asistencia", (int) intentosHoy);
        }

        if (en(rol, Rol.ADMIN, Rol.CONTABILIDAD)) {
            long borradores = planillaRepository.findAll().stream()
                    .filter(p -> p.getEstado() == EstadoPlanilla.BORRADOR).count();
            agregar(avisos, "planillas", "alerta", "Planillas por aprobar", "generadas por RRHH",
                    "/planillas", (int) borradores);
            long pagosVencidos = pagoRepository.findByEstado("PENDIENTE").stream()
                    .filter(p -> p.getFechaProgramada() != null && p.getFechaProgramada().isBefore(hoy)).count();
            agregar(avisos, "pagos", "peligro", "Pagos vencidos", "programados para fechas pasadas",
                    "/pagos", (int) pagosVencidos);
        }

        if (en(rol, Rol.ADMIN, Rol.CONTABILIDAD)) {
            agregar(avisos, "oc-aprobar", "alerta", "Órdenes de compra por aprobar", "pedidas por Administración o Almacén",
                    "/ordenes-compra", (int) ordenCompraRepository.countByEstado(desarrolloWeb.backend.entity.OrdenCompra.Estado.PENDIENTE));
            agregar(avisos, "conciliacion", "info", "Movimientos bancarios sin conciliar", "del extracto importado",
                    "/conciliacion", movimientoBancarioRepository.findByConciliadoTipoIsNull().size());
        }
        if (en(rol, Rol.ADMIN, Rol.ADMINISTRACION, Rol.ALMACEN)) {
            agregar(avisos, "oc-recibir", "info", "Órdenes de compra por recibir", "aprobadas, esperando la mercadería",
                    "/ordenes-compra", (int) ordenCompraRepository.countByEstado(desarrolloWeb.backend.entity.OrdenCompra.Estado.APROBADA));
        }

        if (en(rol, Rol.ADMIN, Rol.CONTABILIDAD, Rol.ADMINISTRACION)) {
            agregar(avisos, "cobranzas", "peligro", "Facturas con cuotas vencidas", "clientes con deuda atrasada",
                    "/cobranzas", cobranzaService.resumen().facturasVencidas());
        }

        if (en(rol, Rol.ADMIN, Rol.ADMINISTRACION, Rol.ALMACEN)) {
            List<ProductoStock> stock = inventarioService.listar();
            agregar(avisos, "sin-stock", "peligro", "Productos sin stock", "no se pueden vender",
                    "/inventario", (int) stock.stream().filter(p -> p.activo() && p.estado() == EstadoStock.SIN_STOCK).count());
            agregar(avisos, "stock-bajo", "alerta", "Productos con stock bajo", "en el mínimo o por debajo",
                    "/inventario", (int) stock.stream().filter(p -> p.activo() && p.estado() == EstadoStock.BAJO).count());
            agregar(avisos, "despachos", "alerta", "Ventas por despachar", "sin guía de remisión",
                    "/guias", reporteVentasService.porDespachar().size());
        }

        // Tareas que asignó y ya terminaron (última semana)
        if (en(rol, Rol.ADMIN, Rol.RRHH, Rol.CONTABILIDAD, Rol.ADMINISTRACION)) {
            agregar(avisos, "tareas-hechas", "info", "Tareas terminadas", "de las que asignaste, en los últimos 7 días",
                    "/tareas", tareaRepository.findByCreadaPorAndEstadoAndCompletadaEnAfter(
                            username, Tarea.Estado.HECHA, ahora.minusDays(DIAS_NOVEDAD)).size());
        }

        // Mi espacio: lo del propio trabajador
        Trabajador yo = fichaService.buscar(username).orElse(null);
        if (yo != null) {
            agregar(avisos, "mis-tareas", "alerta", "Tareas pendientes", "asignadas a ti", "/mis-tareas",
                    (int) tareaRepository.countByTrabajadorIdAndEstadoIn(yo.getId(),
                            Set.of(Tarea.Estado.PENDIENTE, Tarea.Estado.EN_PROCESO)));
            agregar(avisos, "mis-ausencias", "info", "Solicitudes respondidas", "por RRHH en los últimos 7 días",
                    "/mis-ausencias", (int) ausenciaRepository.findByTrabajadorIdAndResueltaEnAfter(
                            yo.getId(), ahora.minusDays(DIAS_NOVEDAD)).stream()
                            .filter(a -> !username.equals(a.getResueltaPor())).count());
            agregar(avisos, "mis-boletas", "info", "Boleta nueva", "planilla aprobada en los últimos 7 días",
                    "/mis-boletas", (int) detalleRepository.buscarBoletas(yo.getId(), EstadoPlanilla.APROBADA).stream()
                            .filter(d -> d.getPlanilla().getFechaAprobacion() != null
                                    && d.getPlanilla().getFechaAprobacion().isAfter(ahora.minusDays(DIAS_NOVEDAD)))
                            .count());
        }
        return avisos;
    }

    private static void agregar(List<Notificacion> avisos, String codigo, String nivel, String titulo, String detalle,
                                String ruta, int cantidad) {
        if (cantidad > 0) {
            avisos.add(new Notificacion(codigo, nivel, titulo, detalle, ruta, cantidad));
        }
    }

    private static boolean en(Rol rol, Rol... roles) {
        for (Rol r : roles) {
            if (r == rol) return true;
        }
        return false;
    }
}
