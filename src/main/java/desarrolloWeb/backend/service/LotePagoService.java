package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.LotePagoDtos.Canal;
import desarrolloWeb.backend.dto.LotePagoDtos.CrearLoteRequest;
import desarrolloWeb.backend.dto.LotePagoDtos.LoteResponse;
import desarrolloWeb.backend.entity.LotePagoBancario;
import desarrolloWeb.backend.entity.LotePagoBancarioDetalle;
import desarrolloWeb.backend.entity.Pago;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.LotePagoBancarioDetalleRepository;
import desarrolloWeb.backend.repository.LotePagoBancarioRepository;
import desarrolloWeb.backend.repository.PagoRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class LotePagoService {
    private final PagoRepository pagoRepository;
    private final LotePagoBancarioRepository loteRepository;
    private final LotePagoBancarioDetalleRepository detalleRepository;

    public LotePagoService(PagoRepository pagoRepository, LotePagoBancarioRepository loteRepository,
                           LotePagoBancarioDetalleRepository detalleRepository) {
        this.pagoRepository = pagoRepository;
        this.loteRepository = loteRepository;
        this.detalleRepository = detalleRepository;
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTABILIDAD')")
    @Transactional
    public LoteResponse generar(CrearLoteRequest request, String usuario) {
        if (request.pagoIds().stream().distinct().count() != request.pagoIds().size()) {
            throw new IllegalArgumentException("La selección contiene pagos repetidos");
        }
        List<Pago> pagos = request.pagoIds().stream().map(id -> pagoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el pago " + id))).toList();
        for (Pago pago : pagos) validar(pago, request.canal());

        String codigo = "LP-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase(Locale.ROOT);
        List<String> lineas = new ArrayList<>();
        lineas.add(request.canal() == Canal.BANCO
                ? "documento;beneficiario;banco_destino;tipo_cuenta;cuenta_destino;monto;concepto"
                : "documento;beneficiario;billetera;telefono_billetera;monto;concepto");
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (Pago pago : pagos) {
            Trabajador trabajador = pago.getTrabajador();
            total = total.add(pago.getMonto());
            if (request.canal() == Canal.BANCO) {
                lineas.add(csv(trabajador.getDocumentoIdentidad(), trabajador.getNombres(), trabajador.getBanco(),
                        trabajador.getTipoCuenta(), trabajador.getNumeroCuenta(), pago.getMonto().toPlainString(), pago.getConcepto()));
            } else {
                lineas.add(csv(trabajador.getDocumentoIdentidad(), trabajador.getNombres(), trabajador.getBanco(), trabajador.getTelefono(),
                        pago.getMonto().toPlainString(), pago.getConcepto()));
            }
        }
        String archivo = String.join("\r\n", lineas) + "\r\n";
        String nombre = codigo.toLowerCase(Locale.ROOT) + "-" + request.canal().name().toLowerCase(Locale.ROOT) + ".csv";
        LotePagoBancario lote = new LotePagoBancario();
        lote.setCodigoLote(codigo);
        lote.setBanco(request.bancoOrigen().trim());
        lote.setCuentaCargo(request.cuentaCargo().trim());
        lote.setFechaProceso(request.fechaProceso());
        lote.setCantidadPagos(pagos.size());
        lote.setMontoTotal(total);
        lote.setNombreArchivo(nombre);
        lote.setContenidoTxt(archivo);
        lote.setGeneradoPor(usuario);
        lote.setGeneradoEn(LocalDateTime.now(PortalService.ZONA));
        lote = loteRepository.saveAndFlush(lote);
        for (Pago pago : pagos) {
            LotePagoBancarioDetalle detalle = new LotePagoBancarioDetalle();
            detalle.setLote(lote);
            detalle.setPago(pago);
            detalleRepository.save(detalle);
        }
        return response(lote, request.canal(), archivo);
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTABILIDAD')")
    @Transactional(readOnly = true)
    public List<LoteResponse> listar() {
        return loteRepository.findAllByOrderByGeneradoEnDesc().stream()
                .map(l -> response(l, inferirCanal(l), null)).toList();
    }

    @PreAuthorize("hasAnyRole('ADMIN','CONTABILIDAD')")
    @Transactional(readOnly = true)
    public LoteResponse obtener(Long id) {
        LotePagoBancario lote = loteRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el lote " + id));
        return response(lote, inferirCanal(lote), lote.getContenidoTxt());
    }

    private void validar(Pago pago, Canal canal) {
        if (!"TRABAJADOR".equals(pago.getTipoBeneficiario()) || pago.getTrabajador() == null) {
            throw new ReglaNegocioException("El lote de pago masivo solo admite pagos a trabajadores");
        }
        if (!"PENDIENTE".equals(pago.getEstado()) && !"PENDIENTE_EJECUCION".equals(pago.getEstado())) {
            throw new ReglaNegocioException("El pago " + pago.getId() + " no está pendiente de ejecución o todavía requiere aprobación");
        }
        if (detalleRepository.existsByPago_Id(pago.getId())) {
            throw new ReglaNegocioException("El pago " + pago.getId() + " ya se incluyó en un archivo de pago");
        }
        Trabajador trabajador = pago.getTrabajador();
        if (canal == Canal.BANCO && (vacio(trabajador.getBanco()) || vacio(trabajador.getNumeroCuenta())
                || !("AHORROS".equals(trabajador.getTipoCuenta()) || "CORRIENTE".equals(trabajador.getTipoCuenta())
                || "CCI".equals(trabajador.getTipoCuenta())))) {
            throw new ReglaNegocioException("Completa banco, tipo de cuenta y número de cuenta de " + trabajador.getNombres());
        }
        if (canal == Canal.BILLETERA && (trabajador.getTelefono() == null
                || !trabajador.getTelefono().replaceAll("\\D", "").matches("9\\d{8}"))) {
            throw new ReglaNegocioException("Registra un celular peruano de 9 dígitos para " + trabajador.getNombres());
        }
        if (canal == Canal.BILLETERA && !("YAPE".equalsIgnoreCase(trabajador.getBanco())
                || "PLIN".equalsIgnoreCase(trabajador.getBanco()))) {
            throw new ReglaNegocioException("Indica YAPE o PLIN como billetera del trabajador " + trabajador.getNombres());
        }
    }

    private static boolean vacio(String valor) { return valor == null || valor.isBlank(); }

    private static String csv(String... campos) {
        return java.util.Arrays.stream(campos).map(v -> "\"" + (v == null ? "" : v.replace("\"", "\"\"")) + "\"")
                .collect(java.util.stream.Collectors.joining(";"));
    }

    private static Canal inferirCanal(LotePagoBancario lote) {
        return lote.getNombreArchivo().contains("billetera") ? Canal.BILLETERA : Canal.BANCO;
    }

    private static LoteResponse response(LotePagoBancario lote, Canal canal, String contenido) {
        return new LoteResponse(lote.getId(), lote.getCodigoLote(), canal, lote.getBanco(), lote.getCuentaCargo(),
                lote.getFechaProceso(), lote.getCantidadPagos(), lote.getMontoTotal(), lote.getNombreArchivo(),
                lote.getGeneradoPor(), lote.getGeneradoEn(), contenido);
    }
}
