package br.com.beneditofogao.core;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base de todo teste de integração e de regressão (*ControllerIT). Sobe um PostgreSQL real
 * em container, uma vez por execução, e o Flyway aplica as migrations de verdade. O
 * ServiceConnection liga o datasource ao container, então as variáveis DB_* abaixo só
 * existem para a configuração da aplicação resolver os placeholders.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@TestPropertySource(properties = {"DB_URL=ignorado", "DB_USER=ignorado", "DB_PASSWORD=ignorado", "CORS_ORIGENS=http://localhost:5173"})
public abstract class AbstractIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @LocalServerPort
    protected int port;

    @Autowired
    protected TestRestTemplate restTemplate;

    @Autowired
    protected JdbcTemplate jdbc;

    protected String url(String path) {
        return "http://localhost:" + port + path;
    }
}
