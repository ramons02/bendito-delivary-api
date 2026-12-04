package br.com.beneditofogao.business.conta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Cenário 2 do guia rápido (HU-024, FR-003): com o banco já com contas, um contexto próprio sobe
 * com {@code ADMIN_USUARIO} vazio, outro {@code ADMIN_SENHA_HASH} e uma conta nova em
 * {@code ADMIN_CONTAS_EXTRAS}. Com o banco vazio, a principal vazia impediria a subida; aqui as
 * variáveis são ignoradas, nenhuma conta muda e {@code admin} continua entrando com a senha de
 * sempre.
 *
 * <p>Como a ordem das classes não é garantida, antes do contexto o próprio teste aplica as
 * migrations e, se a tabela ainda estiver vazia, cria a conta {@code admin} como a semeadura da
 * base criaria. Depois guarda a fotografia das contas para comparar.
 */
class ContasIniciaisIT extends AbstractIntegrationTest {

    private static final String OUTRO_RESUMO = new BCryptPasswordEncoder(4).encode("outra-senha-do-ambiente");
    private static final String CONTA_NOVA = "ciit-nova";
    private static final List<Map<String, Object>> CONTAS_ANTES;

    static {
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration").load().migrate();
        try (Connection conexao = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(),
                POSTGRES.getPassword())) {
            try (PreparedStatement insercao = conexao.prepareStatement("""
                    INSERT INTO conta_admin (usuario, senha_resumo)
                    SELECT 'admin', ? WHERE NOT EXISTS (SELECT 1 FROM conta_admin)
                    """)) {
                insercao.setString(1, RESUMO_SENHA_TESTE);
                insercao.executeUpdate();
            }
            CONTAS_ANTES = contas(conexao);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * As propriedades lidas pela {@code ContasIniciais}, gravadas direto: a base já registra
     * {@code ADMIN_SENHA_HASH} e prevaleceria sobre o mesmo nome registrado aqui.
     */
    @DynamicPropertySource
    static void outrasVariaveis(DynamicPropertyRegistry registry) {
        registry.add("admin.usuario", () -> "");
        registry.add("admin.senha-hash", () -> OUTRO_RESUMO);
        registry.add("admin.contas-extras", () -> CONTA_NOVA + ":" + OUTRO_RESUMO);
    }

    @Autowired
    private Environment ambiente;

    private static List<Map<String, Object>> contas(Connection conexao) throws SQLException {
        List<Map<String, Object>> linhas = new ArrayList<>();
        try (PreparedStatement consulta = conexao.prepareStatement(
                "SELECT id, usuario, senha_resumo, ativo FROM conta_admin ORDER BY id");
             ResultSet rs = consulta.executeQuery()) {
            while (rs.next()) {
                linhas.add(Map.of("id", rs.getLong("id"), "usuario", rs.getString("usuario"),
                        "senha_resumo", rs.getString("senha_resumo"), "ativo", rs.getBoolean("ativo")));
            }
        }
        return linhas;
    }

    private List<Map<String, Object>> contasAgora() {
        return jdbc.query("SELECT id, usuario, senha_resumo, ativo FROM conta_admin ORDER BY id",
                (rs, n) -> Map.<String, Object>of("id", rs.getLong("id"), "usuario", rs.getString("usuario"),
                        "senha_resumo", rs.getString("senha_resumo"), "ativo", rs.getBoolean("ativo")));
    }

    @Test
    void comContasNoBancoAsVariaveisSaoIgnoradasENenhumaContaMuda() {
        assertEquals("", ambiente.getProperty("admin.usuario"));
        assertEquals(OUTRO_RESUMO, ambiente.getProperty("admin.senha-hash"));
        assertEquals(CONTA_NOVA + ":" + OUTRO_RESUMO, ambiente.getProperty("admin.contas-extras"));

        List<Map<String, Object>> agora = contasAgora();
        List<Map<String, Object>> admin = agora.stream().filter(c -> "admin".equals(c.get("usuario"))).toList();
        List<Map<String, Object>> adminAntes =
                CONTAS_ANTES.stream().filter(c -> "admin".equals(c.get("usuario"))).toList();
        assertEquals(adminAntes, admin);
        assertEquals(RESUMO_SENHA_TESTE, admin.get(0).get("senha_resumo"));
        assertFalse(agora.stream().anyMatch(c -> CONTA_NOVA.equals(c.get("usuario"))));
        assertEquals(CONTAS_ANTES, agora);
    }

    @Test
    void adminContinuaEntrandoComASenhaDeSempre() {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<Map> resposta = restTemplateSemSessao().postForEntity(url("/api/v1/sessao"),
                new HttpEntity<>(Map.of("usuario", "admin", "senha", SENHA_TESTE), cabecalhos), Map.class);

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals("admin", resposta.getBody().get("usuario"));
    }
}
