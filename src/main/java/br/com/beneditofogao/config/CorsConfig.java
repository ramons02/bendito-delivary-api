package br.com.beneditofogao.config;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

/**
 * Libera as chamadas do front-end. As origens autorizadas vêm da variável de ambiente
 * CORS_ORIGENS, separadas por vírgula, e mudam a cada ambiente.
 *
 * <p>Desde a HU-013 o CORS é um filtro que roda antes do filtro de sessão: a
 * pré-verificação é respondida sem exigir sessão, e o {@code 401} do filtro de
 * sessão já sai com os cabeçalhos de liberação, para a tela conseguir lê-lo.
 */
@Configuration
public class CorsConfig {

    static final int ORDEM_DO_FILTRO_CORS = SegurancaConfig.ORDEM_DO_FILTRO_DE_SESSAO - 10;

    private final String[] origens;

    public CorsConfig(@Value("${cors.origens}") String[] origens) {
        this.origens = origens;
    }

    @Bean
    public FilterRegistrationBean<CorsFilter> filtroCors() {
        CorsConfiguration liberacao = new CorsConfiguration();
        liberacao.setAllowedOrigins(List.of(origens));
        liberacao.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        liberacao.addAllowedHeader(CorsConfiguration.ALL);
        // O cookie da sessão só vai e volta com credenciais liberadas.
        liberacao.setAllowCredentials(true);
        // O nome do CSV baixado vem no Content-Disposition e os segundos do bloqueio no
        // Retry-After; sem expor os cabeçalhos, o navegador os esconde do front-end
        // servido em outra origem.
        liberacao.setExposedHeaders(List.of("Content-Disposition", "Retry-After"));

        UrlBasedCorsConfigurationSource fonte = new UrlBasedCorsConfigurationSource();
        fonte.registerCorsConfiguration("/api/**", liberacao);

        FilterRegistrationBean<CorsFilter> registro = new FilterRegistrationBean<>(new CorsFilter(fonte));
        registro.setOrder(ORDEM_DO_FILTRO_CORS);
        return registro;
    }
}
