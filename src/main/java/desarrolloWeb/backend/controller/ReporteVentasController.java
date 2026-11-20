package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.ReporteVentasDtos.PorDespachar;
import desarrolloWeb.backend.dto.ReporteVentasDtos.PorProducto;
import desarrolloWeb.backend.dto.ReporteVentasDtos.PorVendedor;
import desarrolloWeb.backend.service.ReporteVentasService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/* Reportes de ventas y despachos pendientes (mismos permisos de lectura que /api/ventas) */
@RestController
@RequestMapping("/api/ventas")
public class ReporteVentasController {

    private final ReporteVentasService reporteVentasService;

    public ReporteVentasController(ReporteVentasService reporteVentasService) {
        this.reporteVentasService = reporteVentasService;
    }

    @GetMapping("/reportes/por-vendedor")
    public ResponseEntity<List<PorVendedor>> porVendedor(@RequestParam LocalDate desde, @RequestParam LocalDate hasta) {
        return ResponseEntity.ok(reporteVentasService.porVendedor(desde, hasta));
    }

    @GetMapping("/reportes/por-producto")
    public ResponseEntity<List<PorProducto>> porProducto(@RequestParam LocalDate desde, @RequestParam LocalDate hasta) {
        return ResponseEntity.ok(reporteVentasService.porProducto(desde, hasta));
    }

    /* Ventas con mercadería sin guía de remisión: lo que Almacén tiene que despachar */
    @GetMapping("/por-despachar")
    public ResponseEntity<List<PorDespachar>> porDespachar() {
        return ResponseEntity.ok(reporteVentasService.porDespachar());
    }
}
