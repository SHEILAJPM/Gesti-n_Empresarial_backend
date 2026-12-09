package desarrolloWeb.backend.service;

import desarrolloWeb.backend.entity.SerieComprobante;
import desarrolloWeb.backend.entity.TipoSerie;
import desarrolloWeb.backend.repository.SerieComprobanteRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/* La numeración debe ser atómica: con la fila de series_comprobante bloqueada, N emisiones simultáneas
   obtienen N números distintos. Se usa una base H2 propia para no compartir estado con otros tests. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:correlativos;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000"
})
@DisplayName("Correlativos concurrentes")
class CorrelativoConcurrenteTest {

    private static final int EMISIONES = 16;

    @Autowired
    private CorrelativoService correlativoService;

    @Autowired
    private SerieComprobanteRepository serieRepository;

    @Test
    @DisplayName("16 emisiones simultáneas no repiten número y avanzan la serie exactamente 16")
    void emisionesSimultaneasNoRepitenNumero() throws Exception {
        SerieComprobante inicial = serieRepository.findByTipo(TipoSerie.FACTURA).orElseThrow();
        inicial.setUltimoNumero(0L);
        serieRepository.saveAndFlush(inicial);

        ExecutorService pool = Executors.newFixedThreadPool(EMISIONES);
        CountDownLatch salida = new CountDownLatch(1);
        List<Future<String>> futuros = new ArrayList<>();
        try {
            for (int i = 0; i < EMISIONES; i++) {
                futuros.add(pool.submit(() -> {
                    salida.await();
                    return correlativoService.siguiente(TipoSerie.FACTURA);
                }));
            }
            salida.countDown();

            Set<String> numeros = new HashSet<>();
            for (Future<String> futuro : futuros) {
                numeros.add(futuro.get(30, TimeUnit.SECONDS));
            }

            assertEquals(EMISIONES, numeros.size(), "no debe haber correlativos repetidos");
            assertTrue(numeros.contains("F001-1"), "debe empezar en 1");
            assertTrue(numeros.contains("F001-" + EMISIONES), "debe llegar al último número");
            assertEquals(EMISIONES, serieRepository.findByTipo(TipoSerie.FACTURA).orElseThrow().getUltimoNumero());
        } finally {
            pool.shutdownNow();
        }
    }
}
