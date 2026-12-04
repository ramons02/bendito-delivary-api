package br.com.beneditofogao.business.sessao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Ponta a ponta do bloqueio do login (HU-013, História 3): cenários 17 a 20 do guia
 * rápido. A base restaura {@code controle_login} depois de cada teste.
 */
class LoginBloqueioIT extends AbstractIntegrationTest {

    private static final String SESSAO = "/api/v1/sessao";
    private static final String INVALIDAS = "Usuário ou senha incorretos.";
    private static final String BLOQUEADO = "Muitas tentativas erradas. Tente de novo em instantes.";

    private ResponseEntity<Map> entrar(String senha) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return restTemplateSemSessao().postForEntity(url(SESSAO),
                new HttpEntity<>(Map.of("usuario", USUARIO_TESTE, "senha", senha), cabecalhos), Map.class);
    }

    private ResponseEntity<Map> errar() {
        return entrar("senha-errada");
    }

    private int falhasSeguidas() {
        return jdbc.queryForObject("SELECT falhas_seguidas FROM controle_login WHERE id = 1", Integer.class);
    }

    private OffsetDateTime bloqueadoAte() {
        return jdbc.queryForObject("SELECT bloqueado_ate FROM controle_login WHERE id = 1", OffsetDateTime.class);
    }

    private long sessoes() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM sessao_admin", Long.class);
    }

    private static void assertRecusa(ResponseEntity<Map> resposta) {
        assertEquals(401, resposta.getStatusCode().value());
        assertEquals(INVALIDAS, resposta.getBody().get("mensagem"));
        assertNull(resposta.getHeaders().getFirst(HttpHeaders.RETRY_AFTER));
        assertNull(resposta.getHeaders().getFirst(HttpHeaders.SET_COOKIE));
    }

    private static long assertBloqueio(ResponseEntity<Map> resposta) {
        assertEquals(429, resposta.getStatusCode().value());
        assertEquals(Map.of("sucesso", false, "mensagem", BLOQUEADO, "erros", List.of(BLOQUEADO)),
                semDadosNulos(resposta.getBody()));
        assertTrue(resposta.getBody().containsKey("dados"));
        assertNull(resposta.getBody().get("dados"));
        assertNull(resposta.getHeaders().getFirst(HttpHeaders.SET_COOKIE));
        String retryAfter = resposta.getHeaders().getFirst(HttpHeaders.RETRY_AFTER);
        assertNotNull(retryAfter);
        return Long.parseLong(retryAfter);
    }

    private static Map<String, Object> semDadosNulos(Map<String, Object> corpo) {
        return Map.of("sucesso", corpo.get("sucesso"), "mensagem", corpo.get("mensagem"), "erros", corpo.get("erros"));
    }

    @Test
    void cenario17QuatroErrosNaoBloqueiam() {
        for (int i = 1; i <= 4; i++) {
            assertRecusa(errar());
            assertEquals(i, falhasSeguidas());
        }
        assertNull(bloqueadoAte());
    }

    @Test
    void cenario18QuintaTentativaBloqueiaENemASenhaCorretaEntra() {
        for (int i = 0; i < 4; i++) {
            assertRecusa(errar());
        }
        OffsetDateTime antes = agora();

        ResponseEntity<Map> quinta = errar();

        OffsetDateTime depois = agora();
        assertEquals(30, assertBloqueio(quinta));
        assertEquals(0, falhasSeguidas());
        OffsetDateTime fim = bloqueadoAte();
        assertFalse(fim.isBefore(antes.plusSeconds(30).minusNanos(1_000)), fim.toString());
        assertFalse(fim.isAfter(depois.plusSeconds(30)), fim.toString());

        long sessoesAntes = sessoes();
        ResponseEntity<Map> correta = entrar(SENHA_TESTE);

        long falta = assertBloqueio(correta);
        assertTrue(falta >= 1 && falta <= 30, String.valueOf(falta));
        assertEquals(sessoesAntes, sessoes());
        assertEquals(0, falhasSeguidas());
        assertEquals(fim.toInstant(), bloqueadoAte().toInstant());
    }

    @Test
    void cenario18RetryAfterDevolveOTempoQueFaltaArredondadoParaCima() {
        jdbc.update("UPDATE controle_login SET bloqueado_ate = ? WHERE id = 1",
                agora().plusSeconds(10).plusNanos(500_000_000));

        long falta = assertBloqueio(entrar(SENHA_TESTE));

        assertTrue(falta == 10 || falta == 11, String.valueOf(falta));
    }

    @Test
    void cenario19FimDoBloqueioLiberaEOPrimeiroErroGrava1() {
        for (int i = 0; i < 5; i++) {
            errar();
        }
        jdbc.update("UPDATE controle_login SET bloqueado_ate = ? WHERE id = 1", agora().minusSeconds(1));

        assertRecusa(errar());

        assertEquals(1, falhasSeguidas());
        assertEquals(200, entrar(SENHA_TESTE).getStatusCode().value());
        assertEquals(0, falhasSeguidas());
    }

    @Test
    void cenario20AcertoZeraAContagem() {
        for (int i = 0; i < 3; i++) {
            assertRecusa(errar());
        }
        ResponseEntity<Map> acerto = entrar(SENHA_TESTE);
        assertEquals(200, acerto.getStatusCode().value());
        assertEquals(0, falhasSeguidas());
        String cookie = acerto.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        String codigo = cookie.substring("bf_sessao=".length(), cookie.indexOf(';'));
        assertEquals(204, comCookie(codigo).exchange(url(SESSAO), HttpMethod.DELETE, null, Void.class)
                .getStatusCode().value());

        for (int i = 0; i < 4; i++) {
            assertRecusa(errar());
        }
        assertEquals(4, falhasSeguidas());
        assertEquals(30, assertBloqueio(errar()));
    }
}
