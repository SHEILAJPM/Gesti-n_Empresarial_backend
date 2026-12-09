package desarrolloWeb.backend.service;

import desarrolloWeb.backend.entity.SerieComprobante;
import desarrolloWeb.backend.entity.TipoSerie;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.SerieComprobanteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/* Asigna el siguiente número de una serie de forma atómica. La fila de series_comprobante se bloquea
   con PESSIMISTIC_WRITE, así dos transacciones concurrentes se turnan en lugar de leer el mismo máximo.
   El número se reserva dentro de la misma transacción de la venta: si la venta falla, no se consume. */
@Service
public class CorrelativoService {

    private final SerieComprobanteRepository serieRepository;
    private final FacturacionService facturacionService;

    public CorrelativoService(SerieComprobanteRepository serieRepository, FacturacionService facturacionService) {
        this.serieRepository = serieRepository;
        this.facturacionService = facturacionService;
    }

    /* Devuelve, por ejemplo, F001-42 y deja la serie en 42 */
    @Transactional
    public String siguiente(TipoSerie tipo) {
        SerieComprobante serie = serieRepository.buscarParaActualizar(tipo)
                .orElseThrow(() -> new IllegalStateException(
                        "No está configurada la serie " + tipo.getSerie() + " en series_comprobante"));
        if (!serie.isActivo()) {
            throw new ReglaNegocioException("La serie " + serie.getSerie() + " está inactiva");
        }

        long local = serie.getUltimoNumero() + 1;
        int numero = facturacionService.siguienteCorrelativo(tipo.getCodigoSunat(), serie.getSerie(), Math.toIntExact(local));
        // El proveedor puede conocer un número mayor si se emitió por su portal: se toma el mayor
        if (numero < local) {
            numero = Math.toIntExact(local);
        }
        serie.setUltimoNumero((long) numero);
        return serie.getSerie() + "-" + numero;
    }

    /* Número que se usaría si se emitiera ahora; no reserva ni modifica la serie */
    @Transactional(readOnly = true)
    public String previsualizar(TipoSerie tipo) {
        SerieComprobante serie = serieRepository.findByTipo(tipo)
                .orElseThrow(() -> new IllegalStateException(
                        "No está configurada la serie " + tipo.getSerie() + " en series_comprobante"));
        return serie.getSerie() + "-" + (serie.getUltimoNumero() + 1);
    }
}
