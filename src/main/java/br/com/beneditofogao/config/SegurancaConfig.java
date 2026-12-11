package br.com.beneditofogao.config;

import br.com.beneditofogao.business.sessao.ISessaoService;
import br.com.beneditofogao.business.sessao.SessaoFiltro;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.ObjectMapper;

/**
 * Proteção das rotas pela sessão do administrador (HU-013). O filtro vale para
 * {@code /api/*} e roda depois do CORS, para que o {@code 401} leve os cabeçalhos
 * de liberação e a tela consiga lê-lo.
 */
@Configuration
public class SegurancaConfig {

    static final int ORDEM_DO_FILTRO_DE_SESSAO = Ordered.HIGHEST_PRECEDENCE + 20;

    /** Confere a senha pelo custo gravado no próprio resumo. */
    @Bean
    public PasswordEncoder codificadorDeSenha() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public FilterRegistrationBean<SessaoFiltro> filtroDeSessao(ISessaoService service, ObjectMapper json) {
        FilterRegistrationBean<SessaoFiltro> registro = new FilterRegistrationBean<>(new SessaoFiltro(service, json));
        registro.addUrlPatterns("/api/*");
        registro.setOrder(ORDEM_DO_FILTRO_DE_SESSAO);
        return registro;
    }
}
