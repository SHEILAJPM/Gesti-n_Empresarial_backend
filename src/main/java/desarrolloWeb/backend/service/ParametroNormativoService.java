package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.ParametroNormativoDtos.CrearParametroRequest;
import desarrolloWeb.backend.dto.ParametroNormativoDtos.ParametroResponse;
import desarrolloWeb.backend.entity.ParametroNormativo;
import desarrolloWeb.backend.entity.ParametroNormativo.TipoDato;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.ParametroNormativoRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;

/* Parámetros normativos vigentes por fecha: tasas, umbrales, obligatoriedad SIRE y plazos de conservación. */
@Service
public class ParametroNormativoService {

    public static final String REGIMEN_TRIBUTARIO = "REGIMEN_TRIBUTARIO";
    public static final String SIRE_OBLIGATORIO_DESDE = "SIRE_OBLIGATORIO_DESDE";
    public static final String SIRE_BLOQUEAR_PLE_RVIE_RCE = "SIRE_BLOQUEAR_PLE_RVIE_RCE";
    public static final String PLE_KARDEX_OBLIGATORIO = "PLE_KARDEX_OBLIGATORIO";
    public static final String RETENCION_LIBROS_ANIOS = "RETENCION_LIBROS_ANIOS";
    public static final String RETENCION_COMPROBANTES_ANIOS = "RETENCION_COMPROBANTES_ANIOS";
    public static final String PLAZO_BAJA_FACTURA_DIAS = "PLAZO_BAJA_FACTURA_DIAS";
    public static final String PLAZO_BAJA_BOLETA_DIAS = "PLAZO_BAJA_BOLETA_DIAS";

    private static final YearMonth SIRE_INICIO_DEFECTO = YearMonth.of(2026, 1);

    private final ParametroNormativoRepository repository;

    public ParametroNormativoService(ParametroNormativoRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<ParametroResponse> listar() {
        return repository.findAllByOrderByCategoriaAscCodigoAscVigenteDesdeDesc().stream()
                .map(ParametroNormativoService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public String obtenerValor(String codigo, LocalDate fecha) {
        return repository.buscarVigentes(codigo, fecha).stream()
                .findFirst()
                .map(ParametroNormativo::getValor)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No existe un parámetro normativo vigente para " + codigo + " en " + fecha));
    }

    @Transactional(readOnly = true)
    public boolean obtenerBooleano(String codigo, LocalDate fecha, boolean defecto) {
        return repository.buscarVigentes(codigo, fecha).stream()
                .findFirst()
                .map(p -> Boolean.parseBoolean(p.getValor().trim()))
                .orElse(defecto);
    }

    @Transactional(readOnly = true)
    public int obtenerEntero(String codigo, LocalDate fecha, int defecto) {
        return repository.buscarVigentes(codigo, fecha).stream()
                .findFirst()
                .map(p -> Integer.parseInt(p.getValor().trim()))
                .orElse(defecto);
    }

    @Transactional(readOnly = true)
    public boolean esSireObligatorio(int anio, int mes) {
        YearMonth periodo = YearMonth.of(anio, mes);
        YearMonth inicio = repository.buscarVigentes(SIRE_OBLIGATORIO_DESDE, periodo.atEndOfMonth()).stream()
                .findFirst()
                .map(p -> YearMonth.parse(p.getValor().trim()))
                .orElse(SIRE_INICIO_DEFECTO);
        return !periodo.isBefore(inicio);
    }

    @Transactional(readOnly = true)
    public boolean debeBloquearPleRvieRce(int anio, int mes) {
        if (!esSireObligatorio(anio, mes)) {
            return false;
        }
        LocalDate fecha = YearMonth.of(anio, mes).atEndOfMonth();
        return obtenerBooleano(SIRE_BLOQUEAR_PLE_RVIE_RCE, fecha, true);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ParametroResponse crear(CrearParametroRequest req, String usuario) {
        String codigo = req.codigo().trim().toUpperCase(Locale.ROOT);
        if (req.vigenteHasta() != null && req.vigenteHasta().isBefore(req.vigenteDesde())) {
            throw new IllegalArgumentException("La fecha 'vigenteHasta' no puede ser anterior a 'vigenteDesde'");
        }
        if (repository.findByCodigoAndVigenteDesde(codigo, req.vigenteDesde()).isPresent()) {
            throw new ReglaNegocioException("Ya existe el parámetro " + codigo + " desde " + req.vigenteDesde());
        }
        List<ParametroNormativo> versiones = repository.findAllByCodigoOrderByVigenteDesdeAsc(codigo);
        ParametroNormativo anterior = versiones.stream()
                .filter(v -> v.getVigenteDesde().isBefore(req.vigenteDesde()))
                .reduce((a, b) -> b).orElse(null);
        boolean hayVersionPosterior = versiones.stream().anyMatch(v -> v.getVigenteDesde().isAfter(req.vigenteDesde()));
        if (hayVersionPosterior || (anterior != null && anterior.getVigenteHasta() != null
                && !anterior.getVigenteHasta().isBefore(req.vigenteDesde()))) {
            throw new ReglaNegocioException("La nueva fecha se superpone con otra versión o modifica una vigencia histórica");
        }
        String valor = req.valor().trim();
        validarValor(req.tipoDato(), valor);

        ParametroNormativo p = new ParametroNormativo();
        p.setCodigo(codigo);
        p.setCategoria(req.categoria());
        p.setValor(valor);
        p.setTipoDato(req.tipoDato());
        p.setDescripcion(req.descripcion().trim());
        p.setVigenteDesde(req.vigenteDesde());
        p.setVigenteHasta(req.vigenteHasta());
        p.setFuenteNormativa(req.fuenteNormativa() == null || req.fuenteNormativa().isBlank()
                ? null : req.fuenteNormativa().trim());
        p.setActivo(true);
        p.setActualizadoPor(usuario);
        p.setActualizadoEn(LocalDateTime.now(PortalService.ZONA));
        if (anterior != null && (anterior.getVigenteHasta() == null
                || anterior.getVigenteHasta().isAfter(req.vigenteDesde().minusDays(1)))) {
            anterior.setVigenteHasta(req.vigenteDesde().minusDays(1));
            anterior.setActualizadoPor(usuario);
            anterior.setActualizadoEn(LocalDateTime.now(PortalService.ZONA));
            repository.save(anterior);
        }
        return toResponse(repository.save(p));
    }

    private static void validarValor(TipoDato tipo, String valor) {
        switch (tipo) {
            case NUMERO -> {
                try {
                    Integer.parseInt(valor);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("El parámetro espera un número entero");
                }
            }
            case DECIMAL -> {
                try {
                    new BigDecimal(valor);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("El parámetro espera un número decimal válido");
                }
            }
            case BOOLEANO -> {
                if (!"true".equalsIgnoreCase(valor) && !"false".equalsIgnoreCase(valor)) {
                    throw new IllegalArgumentException("El parámetro espera 'true' o 'false'");
                }
            }
            case FECHA -> {
                try {
                    LocalDate.parse(valor);
                } catch (RuntimeException e) {
                    throw new IllegalArgumentException("El parámetro espera una fecha ISO (AAAA-MM-DD)");
                }
            }
            case PERIODO -> {
                try {
                    YearMonth.parse(valor);
                } catch (RuntimeException e) {
                    throw new IllegalArgumentException("El parámetro espera un periodo AAAA-MM (p. ej. 2026-01)");
                }
            }
            case TEXTO -> {
                if (valor.isBlank()) {
                    throw new IllegalArgumentException("El valor no puede estar vacío");
                }
            }
        }
    }

    private static ParametroResponse toResponse(ParametroNormativo p) {
        return new ParametroResponse(
                p.getId(), p.getCodigo(), p.getCategoria(), p.getValor(), p.getTipoDato(),
                p.getDescripcion(), p.getVigenteDesde(), p.getVigenteHasta(), p.getFuenteNormativa(),
                p.isActivo(), p.getActualizadoPor(), p.getActualizadoEn());
    }
}
