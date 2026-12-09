package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.AsientoDtos.CrearRequest;
import desarrolloWeb.backend.dto.AsientoDtos.PeriodoRequest;
import desarrolloWeb.backend.dto.AsientoDtos.Response;
import desarrolloWeb.backend.dto.AsientoDtos.ReversoRequest;
import desarrolloWeb.backend.dto.ReportesContablesDtos.BalanceComprobacion;
import desarrolloWeb.backend.dto.ReportesContablesDtos.BalanceGeneral;
import desarrolloWeb.backend.dto.ReportesContablesDtos.EstadoFinanciero;
import desarrolloWeb.backend.dto.ReportesContablesDtos.FlujoCaja;
import desarrolloWeb.backend.dto.ReportesContablesDtos.Mayor;
import desarrolloWeb.backend.entity.Asiento;
import desarrolloWeb.backend.repository.AsientoRepository;
import desarrolloWeb.backend.service.AsientoService;
import desarrolloWeb.backend.service.ReporteContableService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/contabilidad")
public class AsientoController {
    private final AsientoService asientoService;
    private final AsientoRepository asientoRepository;
    private final ReporteContableService reporteService;

    public AsientoController(AsientoService asientoService, AsientoRepository asientoRepository,
                             ReporteContableService reporteService) {
        this.asientoService = asientoService;
        this.asientoRepository = asientoRepository;
        this.reporteService = reporteService;
    }

    @PostMapping("/asientos")
    public ResponseEntity<Response> contabilizar(@Valid @RequestBody CrearRequest request,
                                                  Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(asientoService.contabilizar(request, authentication.getName()));
    }

    @GetMapping("/asientos/{id}")
    public ResponseEntity<Response> obtener(@PathVariable Long id) {
        return asientoRepository.buscarCompleto(id).map(AsientoController::mapear)
                .map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/asientos/{id}/reversar")
    public ResponseEntity<Response> reversar(@PathVariable Long id, @Valid @RequestBody ReversoRequest request,
                                              Authentication authentication) {
        return ResponseEntity.ok(asientoService.reversar(id, request.fecha(), request.glosa(), authentication.getName()));
    }

    @PostMapping("/periodos/{anio}/{mes}/cerrar")
    public ResponseEntity<?> cerrar(@PathVariable int anio, @PathVariable int mes,
                                     @Valid @RequestBody PeriodoRequest request, Authentication authentication) {
        return ResponseEntity.ok(asientoService.cerrarPeriodo(anio, mes, request.observacion(), authentication.getName()));
    }

    @PostMapping("/periodos/{anio}/{mes}/reabrir")
    public ResponseEntity<?> reabrir(@PathVariable int anio, @PathVariable int mes, Authentication authentication) {
        return ResponseEntity.ok(asientoService.reabrirPeriodo(anio, mes, authentication.getName()));
    }

    @GetMapping("/libro-diario")
    public List<Response> libroDiario(@RequestParam LocalDate desde, @RequestParam LocalDate hasta) {
        if (hasta.isBefore(desde)) throw new IllegalArgumentException("Indica un periodo válido");
        return asientoRepository.buscarPorRango(desde, hasta).stream().map(AsientoController::mapear).toList();
    }

    @GetMapping("/mayor/{cuentaId}")
    public Mayor mayor(@PathVariable Long cuentaId, @RequestParam LocalDate desde, @RequestParam LocalDate hasta) {
        return reporteService.mayor(cuentaId, desde, hasta);
    }

    @GetMapping("/balance-comprobacion")
    public BalanceComprobacion balanceComprobacion(@RequestParam LocalDate hasta) {
        return reporteService.balanceComprobacion(hasta);
    }

    @GetMapping("/balance-general")
    public BalanceGeneral balanceGeneral(@RequestParam LocalDate hasta) {
        return reporteService.balanceGeneral(hasta);
    }

    @GetMapping("/estado-resultados")
    public EstadoFinanciero estadoResultados(@RequestParam LocalDate desde, @RequestParam LocalDate hasta) {
        return reporteService.estadoResultados(desde, hasta);
    }

    @GetMapping("/flujo-caja")
    public FlujoCaja flujoCaja(@RequestParam LocalDate desde, @RequestParam LocalDate hasta) {
        return reporteService.flujoCaja(desde, hasta);
    }

    private static Response mapear(Asiento a) {
        return new Response(a.getId(), a.getNumeroAsiento(), a.getFecha(), a.getPeriodo().getAnio(), a.getPeriodo().getMes(),
                a.getDiario().getCodigo(), a.getGlosa(), a.getOrigenTipo(), a.getOrigenId(), a.getEstado(), a.getReversoDeId(),
                a.getMoneda(), a.getTipoCambio(), a.getTotalDebe(), a.getTotalHaber(), a.getCreadoPor(), a.getCreadoEn(),
                a.getLineas().stream().map(l -> new desarrolloWeb.backend.dto.AsientoDtos.LineaResponse(l.getOrden(),
                        l.getCuenta().getCodigo(), l.getCuenta().getNombre(),
                        l.getCentroCosto() == null ? null : l.getCentroCosto().getCodigo(), l.getGlosa(), l.getDebe(), l.getHaber(),
                        l.getDocumentoTercero(), l.getComprobanteRef())).toList());
    }
}
