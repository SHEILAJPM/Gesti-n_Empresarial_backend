package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.ParametroNormativoDtos.CrearParametroRequest;
import desarrolloWeb.backend.entity.ParametroNormativo;
import desarrolloWeb.backend.repository.ParametroNormativoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ParametroNormativoServiceTest {
    @Mock private ParametroNormativoRepository repository;

    @Test
    void crearVersionCierraLaAnteriorYConservaSuValor() {
        ParametroNormativo anterior = new ParametroNormativo();
        anterior.setCodigo("RMV");
        anterior.setCategoria(ParametroNormativo.Categoria.LABORAL);
        anterior.setValor("1130.00");
        anterior.setTipoDato(ParametroNormativo.TipoDato.DECIMAL);
        anterior.setDescripcion("Remuneración mínima vital");
        anterior.setVigenteDesde(LocalDate.of(2025, 1, 1));
        when(repository.findByCodigoAndVigenteDesde("RMV", LocalDate.of(2026, 10, 1))).thenReturn(Optional.empty());
        when(repository.findAllByCodigoOrderByVigenteDesdeAsc("RMV")).thenReturn(List.of(anterior));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ParametroNormativoService service = new ParametroNormativoService(repository);
        service.crear(new CrearParametroRequest("RMV", ParametroNormativo.Categoria.LABORAL, "1230.00",
                ParametroNormativo.TipoDato.DECIMAL, "Remuneración mínima vital", LocalDate.of(2026, 10, 1),
                null, "Norma"), "admin");

        assertThat(anterior.getValor()).isEqualTo("1130.00");
        assertThat(anterior.getVigenteHasta()).isEqualTo(LocalDate.of(2026, 9, 30));
        org.mockito.Mockito.verify(repository).save(anterior);
    }
}
