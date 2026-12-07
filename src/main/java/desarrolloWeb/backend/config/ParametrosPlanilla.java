package desarrolloWeb.backend.config;

import desarrolloWeb.backend.entity.ParametroNormativo;
import desarrolloWeb.backend.repository.ParametroNormativoRepository;
import desarrolloWeb.backend.util.CalculadoraPlanilla;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

/* Legal payroll parameters are loaded from the effective-dated normative table. */
@Component
public class ParametrosPlanilla {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private final ParametroNormativoRepository repository;

    /* Used by isolated unit tests. The application uses the repository constructor. */
    public ParametrosPlanilla() {
        this.repository = null;
    }

    @Autowired
    public ParametrosPlanilla(ParametroNormativoRepository repository) {
        this.repository = repository;
    }

    public CalculadoraPlanilla.Parametros vigentes() {
        return vigentes(LocalDate.now(LIMA));
    }

    public CalculadoraPlanilla.Parametros vigentes(LocalDate fecha) {
        CalculadoraPlanilla.Parametros referencia = CalculadoraPlanilla.Parametros.REFERENCIALES;
        if (repository == null) return referencia;
        Map<String, BigDecimal> comisiones = Map.of(
                "Habitat", decimal("AFP_HABITAT_FLUJO", fecha, referencia.comisionesFlujo().get("Habitat")),
                "Integra", decimal("AFP_INTEGRA_FLUJO", fecha, referencia.comisionesFlujo().get("Integra")),
                "Prima", decimal("AFP_PRIMA_FLUJO", fecha, referencia.comisionesFlujo().get("Prima")),
                "Profuturo", decimal("AFP_PROFUTURO_FLUJO", fecha, referencia.comisionesFlujo().get("Profuturo")));
        Map<String, BigDecimal> comisionesSaldo = Map.of(
                "Habitat", decimal("AFP_HABITAT_SALDO", fecha, referencia.comisionesSaldo().get("Habitat")),
                "Integra", decimal("AFP_INTEGRA_SALDO", fecha, referencia.comisionesSaldo().get("Integra")),
                "Prima", decimal("AFP_PRIMA_SALDO", fecha, referencia.comisionesSaldo().get("Prima")),
                "Profuturo", decimal("AFP_PROFUTURO_SALDO", fecha, referencia.comisionesSaldo().get("Profuturo")));
        return new CalculadoraPlanilla.Parametros(
                decimal("UIT", fecha, referencia.uit()), decimal("RMV", fecha, referencia.rmv()),
                decimal("RMA", fecha, referencia.rma()), decimal("ONP", fecha, referencia.tasaOnp()),
                decimal("AFP_APORTE", fecha, referencia.aporteAfp()), decimal("AFP_SEGURO", fecha, referencia.primaAfp()),
                decimal("ESSALUD", fecha, referencia.tasaEssalud()),
                decimal("ASIGNACION_FAMILIAR", fecha, referencia.asignacionFamiliar()), comisiones, comisionesSaldo);
    }

    private BigDecimal decimal(String codigo, LocalDate fecha, BigDecimal defecto) {
        if (repository == null) return defecto; // Constructor auxiliar para pruebas aisladas.
        return repository.buscarVigentes(codigo, fecha).stream()
                .findFirst().map(ParametroNormativo::getValor).map(BigDecimal::new)
                .orElseThrow(() -> new desarrolloWeb.backend.exception.RecursoNoEncontradoException(
                        "No existe el parámetro laboral " + codigo + " vigente al " + fecha));
    }
}
