package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.InventarioDtos.AlmacenRequest;
import desarrolloWeb.backend.dto.InventarioDtos.AlmacenResponse;
import desarrolloWeb.backend.entity.Almacen;
import desarrolloWeb.backend.entity.StockAlmacen;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.AlmacenRepository;
import desarrolloWeb.backend.repository.StockAlmacenRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/* Almacenes de la empresa. El stock se mueve entre ellos con traslados (Inventario). */
@Service
public class AlmacenService {

    private final AlmacenRepository almacenRepository;
    private final StockAlmacenRepository stockAlmacenRepository;
    private final InventarioService inventarioService;

    public AlmacenService(AlmacenRepository almacenRepository, StockAlmacenRepository stockAlmacenRepository,
                          InventarioService inventarioService) {
        this.almacenRepository = almacenRepository;
        this.stockAlmacenRepository = stockAlmacenRepository;
        this.inventarioService = inventarioService;
    }

    @Transactional
    public List<AlmacenResponse> listar() {
        inventarioService.principal();
        Map<Long, Long> conStock = stockAlmacenRepository.findAll().stream()
                .filter(f -> f.getStock().signum() > 0)
                .collect(Collectors.groupingBy(StockAlmacen::getAlmacenId, Collectors.counting()));
        return almacenRepository.findAllByOrderByPrincipalDescNombreAsc().stream()
                .map(a -> respuesta(a, conStock.getOrDefault(a.getId(), 0L).intValue()))
                .toList();
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'ALMACEN')")
    @Transactional
    public AlmacenResponse crear(AlmacenRequest datos) {
        if (almacenRepository.existsByCodigo(datos.codigo())) {
            throw new ReglaNegocioException("Ya existe un almacén con el código " + datos.codigo());
        }
        Almacen a = new Almacen();
        a.setCodigo(datos.codigo());
        aplicar(a, datos);
        return respuesta(almacenRepository.save(a), 0);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'ALMACEN')")
    @Transactional
    public AlmacenResponse actualizar(Long id, AlmacenRequest datos) {
        Almacen a = obtener(id);
        if (!a.getCodigo().equals(datos.codigo()) && almacenRepository.existsByCodigo(datos.codigo())) {
            throw new ReglaNegocioException("Ya existe un almacén con el código " + datos.codigo());
        }
        a.setCodigo(datos.codigo());
        aplicar(a, datos);
        return respuesta(a, contarConStock(id));
    }

    /* Para desactivarlo debe estar vacío (trasladar antes su mercadería) y no ser el principal */
    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'ALMACEN')")
    @Transactional
    public AlmacenResponse cambiarEstado(Long id, boolean activo) {
        Almacen a = obtener(id);
        if (!activo) {
            if (a.isPrincipal()) {
                throw new ReglaNegocioException("El almacén principal no se puede desactivar");
            }
            int conStock = contarConStock(id);
            if (conStock > 0) {
                throw new ReglaNegocioException(a.getNombre() + " todavía tiene stock de " + conStock
                        + " productos: trasládalos a otro almacén antes de desactivarlo");
            }
        }
        a.setActivo(activo);
        return respuesta(a, contarConStock(id));
    }

    private void aplicar(Almacen a, AlmacenRequest datos) {
        a.setNombre(datos.nombre().trim());
        a.setDireccion(datos.direccion() == null || datos.direccion().isBlank() ? null : datos.direccion().trim());
        a.setSedeId(datos.sedeId());
    }

    private int contarConStock(Long almacenId) {
        return (int) stockAlmacenRepository.findByAlmacenId(almacenId).stream().filter(f -> f.getStock().signum() > 0).count();
    }

    private Almacen obtener(Long id) {
        return almacenRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("No existe el almacén " + id));
    }

    private static AlmacenResponse respuesta(Almacen a, int conStock) {
        return new AlmacenResponse(a.getId(), a.getCodigo(), a.getNombre(), a.getDireccion(), a.getSedeId(),
                a.isPrincipal(), a.isActivo(), conStock);
    }
}
