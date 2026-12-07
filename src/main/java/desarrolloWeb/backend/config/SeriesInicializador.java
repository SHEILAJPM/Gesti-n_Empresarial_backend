package desarrolloWeb.backend.config;

import desarrolloWeb.backend.entity.SerieComprobante;
import desarrolloWeb.backend.entity.TipoSerie;
import desarrolloWeb.backend.repository.NotaRepository;
import desarrolloWeb.backend.repository.SerieComprobanteRepository;
import desarrolloWeb.backend.repository.VentaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/* Deja una fila por serie en series_comprobante. La migración V20 ya las crea en una base existente;
   este inicializador cubre los tests con ddl-auto=create-drop y reconcilia el correlativo si alguna
   venta o nota se cargó después de la migración. */
@Component
public class SeriesInicializador implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeriesInicializador.class);

    private final SerieComprobanteRepository serieRepository;
    private final VentaRepository ventaRepository;
    private final NotaRepository notaRepository;

    public SeriesInicializador(SerieComprobanteRepository serieRepository,
                               VentaRepository ventaRepository,
                               NotaRepository notaRepository) {
        this.serieRepository = serieRepository;
        this.ventaRepository = ventaRepository;
        this.notaRepository = notaRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (TipoSerie tipo : TipoSerie.values()) {
            long emitido = maximoEmitido(tipo);
            SerieComprobante serie = serieRepository.findByTipo(tipo).orElseGet(() -> {
                SerieComprobante nueva = new SerieComprobante();
                nueva.setTipo(tipo);
                nueva.setSerie(tipo.getSerie());
                nueva.setUltimoNumero(0L);
                nueva.setActivo(true);
                return nueva;
            });
            if (serie.getUltimoNumero() == null || serie.getUltimoNumero() < emitido) {
                log.info("Serie {}: correlativo reconciliado de {} a {}", tipo.getSerie(),
                        serie.getUltimoNumero(), emitido);
                serie.setUltimoNumero(emitido);
            }
            serieRepository.save(serie);
        }
    }

    private long maximoEmitido(TipoSerie tipo) {
        String prefijo = tipo.getSerie() + "-";
        int desde = tipo.getSerie().length() + 2;
        Long maximo = switch (tipo) {
            case FACTURA, BOLETA -> ventaRepository.maximoCorrelativo(prefijo, desde);
            default -> notaRepository.maximoCorrelativo(prefijo, desde);
        };
        return maximo == null ? 0L : maximo;
    }
}
