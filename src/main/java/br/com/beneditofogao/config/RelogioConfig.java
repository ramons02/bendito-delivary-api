package br.com.beneditofogao.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Relógio da aplicação. O dia de caixa usa a data local do restaurante, então o
 * fuso fica configurável e pode ser fixado nos testes.
 */
@Configuration
public class RelogioConfig {

    @Bean
    public Clock relogio(@Value("${app.fuso:America/Sao_Paulo}") String fuso) {
        return Clock.system(ZoneId.of(fuso));
    }
}
