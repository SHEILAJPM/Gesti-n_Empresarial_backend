package desarrolloWeb.backend.config;

import desarrolloWeb.backend.security.BitacoraFiltro;
import desarrolloWeb.backend.service.BitacoraService;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/* El filtro de la bitácora va después de la cadena de Spring Security (orden -100) para conocer al usuario */
@Configuration
public class BitacoraConfig {

    @Bean
    public FilterRegistrationBean<BitacoraFiltro> filtroBitacora(BitacoraService bitacoraService) {
        FilterRegistrationBean<BitacoraFiltro> registro = new FilterRegistrationBean<>(new BitacoraFiltro(bitacoraService));
        registro.addUrlPatterns("/api/*");
        registro.setOrder(0);
        return registro;
    }
}
