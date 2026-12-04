package br.com.beneditofogao.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Libera as chamadas do front-end. As origens autorizadas vêm da variável de ambiente
 * CORS_ORIGENS, separadas por vírgula, e mudam a cada ambiente.
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    private final String[] origens;

    public CorsConfig(@Value("${cors.origens}") String[] origens) {
        this.origens = origens;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(origens)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                // O nome do CSV baixado vem no Content-Disposition; sem expor o cabeçalho,
                // o navegador o esconde do front-end servido em outra origem.
                .exposedHeaders("Content-Disposition");
    }
}
