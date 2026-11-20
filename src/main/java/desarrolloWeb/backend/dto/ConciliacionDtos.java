package desarrolloWeb.backend.dto;

import desarrolloWeb.backend.entity.MovimientoBancario;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class ConciliacionDtos {

    private ConciliacionDtos() {
    }

    /* Línea del extracto tal como la da el banco (monto con signo: + abono, - cargo) */
    public record LineaExtracto(
            @NotNull(message = "Cada línea necesita su fecha") LocalDate fecha,
            @NotBlank(message = "Cada línea necesita una descripción") @Size(max = 200) String descripcion,
            @Size(max = 60) String referencia,
            @NotNull(message = "Cada línea necesita su monto") @Digits(integer = 10, fraction = 2) BigDecimal monto) {
    }

    public record ImportarRequest(@NotEmpty(message = "El extracto está vacío") @Size(max = 2000, message = "Hasta 2000 líneas por archivo")
                                  List<@Valid LineaExtracto> lineas) {
    }

    public record ResultadoImportacion(int importados, int duplicados, int conciliadosAutomaticamente) {
    }

    public record ConciliarRequest(@NotNull(message = "Indica con qué se concilia") MovimientoBancario.Tipo tipo,
                                   Long objetoId,
                                   @Size(max = 200) String nota) {
    }

    /* Pago o cobro del sistema que podría corresponder a una línea del banco */
    public record Candidato(MovimientoBancario.Tipo tipo, Long id, LocalDate fecha, BigDecimal monto, String descripcion,
                            String referencia, long diasDiferencia, boolean coincideReferencia) {
    }

    public record MovimientoResponse(Long id, LocalDate fecha, String descripcion, String referencia, BigDecimal monto,
                                     MovimientoBancario.Tipo conciliadoTipo, Long conciliadoId, String conciliadoCon,
                                     String conciliadoPor, LocalDateTime conciliadoEn, String nota, int candidatos) {
    }

    public record Resumen(BigDecimal abonos, BigDecimal cargos, BigDecimal neto, int conciliados, int pendientes,
                          List<Candidato> sistemaSinBanco) {
    }
}
