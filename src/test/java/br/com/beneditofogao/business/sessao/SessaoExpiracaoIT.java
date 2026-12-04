package br.com.beneditofogao.business.sessao;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Cenário 12 do guia rápido na API (sessão vencida durante o uso) e o cabeçalho
 * {@code Cache-Control: no-store} do cenário 14, passo 3.
 */
class SessaoExpiracaoIT extends AbstractIntegrationTest {

    private static final String NAO_AUTENTICADO = "Faça o login para continuar.";

    @BeforeEach
    @AfterEach
    void limpar() {
        jdbc.execute("DELETE FROM lancamento");
        jdbc.execute("DELETE FROM dia");
    }

    private static HttpEntity<Map<String, String>> json(Map<String, String> corpo) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(corpo, cabecalhos);
    }

    private ResponseEntity<Map> registrarVenda(TestRestTemplate cliente, Object diaId) {
        return cliente.postForEntity(url("/api/v1/dias/" + diaId + "/lancamentos"),
                json(Map.of("tipo", "VENDA", "valor", "25.00", "canal", "WHATSAPP_BALCAO", "formaPagamento", "PIX")),
                Map.class);
    }

    private void vencerASessaoDeTeste() {
        jdbc.update("""
                UPDATE sessao_admin
                   SET iniciada_em = now() - interval '9 hours', expira_em = now() - interval '1 second'
                 WHERE token_resumo = ?
                """, resumoDe(codigoSessao));
    }

    private long lancamentos() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM lancamento", Long.class);
    }

    @Test
    void cenario12SessaoVencidaNaoGravaENovaSessaoLeOMesmoDia() {
        Map dia = restTemplate.getForEntity(url("/api/v1/dias/atual"), Map.class).getBody();
        Object diaId = dia.get("id");
        ResponseEntity<Map> primeira = registrarVenda(restTemplate, diaId);
        assertEquals(201, primeira.getStatusCode().value());
        Object lancamentoId = primeira.getBody().get("id");

        vencerASessaoDeTeste();
        ResponseEntity<Map> recusada = registrarVenda(restTemplate, diaId);

        assertEquals(401, recusada.getStatusCode().value());
        assertEquals(NAO_AUTENTICADO, recusada.getBody().get("mensagem"));
        assertEquals(1, lancamentos());

        ResponseEntity<Map> entrada = restTemplateSemSessao().postForEntity(url("/api/v1/sessao"),
                json(Map.of("usuario", USUARIO_TESTE, "senha", SENHA_TESTE)), Map.class);
        assertEquals(200, entrada.getStatusCode().value());
        String cookie = entrada.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        String novoCodigo = cookie.substring("bf_sessao=".length(), cookie.indexOf(';'));
        TestRestTemplate novaSessao = comCookie(novoCodigo);

        Map mesmoDia = novaSessao.getForEntity(url("/api/v1/dias/atual"), Map.class).getBody();
        assertEquals(diaId, mesmoDia.get("id"));
        assertEquals(1, ((Number) mesmoDia.get("totalLancamentos")).intValue());
        Map movimentacoes = novaSessao.getForEntity(url("/api/v1/dias/" + diaId + "/lancamentos"), Map.class)
                .getBody();
        List<Map> lista = (List<Map>) movimentacoes.get("itens");
        assertEquals(1, lista.size());
        assertEquals(lancamentoId, lista.get(0).get("id"));
    }

    @Test
    void confirmarComSessaoVencidaRecebe401() {
        vencerASessaoDeTeste();

        ResponseEntity<Map> resposta = restTemplate.getForEntity(url("/api/v1/sessao"), Map.class);

        assertEquals(401, resposta.getStatusCode().value());
        assertEquals(NAO_AUTENTICADO, resposta.getBody().get("mensagem"));
    }

    @Test
    void cenario14RespostasDeApiPedemParaNaoGuardarEmCache() {
        ResponseEntity<Map> comSessao = restTemplate.getForEntity(url("/api/v1/dias/atual"), Map.class);
        assertEquals(200, comSessao.getStatusCode().value());
        assertEquals("no-store", comSessao.getHeaders().getCacheControl());

        ResponseEntity<Map> semSessao = restTemplateSemSessao().getForEntity(url("/api/v1/dias/atual"), Map.class);
        assertEquals(401, semSessao.getStatusCode().value());
        assertEquals("no-store", semSessao.getHeaders().getCacheControl());

        ResponseEntity<Map> entrada = restTemplateSemSessao().postForEntity(url("/api/v1/sessao"),
                json(Map.of("usuario", USUARIO_TESTE, "senha", SENHA_TESTE)), Map.class);
        assertEquals(200, entrada.getStatusCode().value());
        assertEquals("no-store", entrada.getHeaders().getCacheControl());
    }
}
