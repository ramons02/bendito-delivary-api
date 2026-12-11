package br.com.beneditofogao.business.sessao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Sessão ligada à conta (HU-024, FR-004, FR-005 e FR-006, cenário 1 pela API): a entrada lê as
 * contas do banco, a conta desativada é tratada como credencial errada, a sessão só vale com a
 * conta ativa e a confirmação devolve o usuário atual da conta. Usuários com o prefixo
 * {@code scit-}.
 */
class SessaoContaIT extends AbstractIntegrationTest {

    private static final String SESSAO = "/api/v1/sessao";
    private static final String PROTEGIDA = "/api/v1/itens-cardapio";
    private static final String INVALIDAS = "Usuário ou senha incorretos.";
    private static final String NAO_AUTENTICADO = "Faça o login para continuar.";
    private static final String SENHA = "senha-da-conta-scit";

    private ResponseEntity<Map> entrar(String usuario, String senha) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return restTemplateSemSessao().postForEntity(url(SESSAO),
                new HttpEntity<>(Map.of("usuario", usuario, "senha", senha), cabecalhos), Map.class);
    }

    private static String codigoDoCookie(ResponseEntity<?> resposta) {
        String cookie = resposta.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertNotNull(cookie);
        return cookie.substring("bf_sessao=".length(), cookie.indexOf(';'));
    }

    private int falhasSeguidas() {
        return jdbc.queryForObject("SELECT falhas_seguidas FROM controle_login WHERE id = 1", Integer.class);
    }

    private void desativar(Long contaId) {
        jdbc.update("UPDATE conta_admin SET ativo = false WHERE id = ?", contaId);
    }

    private static void assertNaoAutenticado(ResponseEntity<Map> resposta) {
        assertEquals(401, resposta.getStatusCode().value());
        assertEquals(NAO_AUTENTICADO, resposta.getBody().get("mensagem"));
        assertEquals(List.of(NAO_AUTENTICADO), resposta.getBody().get("erros"));
    }

    @Test
    void contaCriadaNoBancoEntraEASessaoFicaLigadaAEla() {
        Long conta = criarConta("scit-entra", SENHA);

        ResponseEntity<Map> resposta = entrar(" SCIT-Entra ", SENHA);

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals("scit-entra", resposta.getBody().get("usuario"));
        String codigo = codigoDoCookie(resposta);
        assertEquals(conta, jdbc.queryForObject("SELECT conta_id FROM sessao_admin WHERE token_resumo = ?",
                Long.class, resumoDe(codigo)));
        assertEquals(200, comCookie(codigo).getForEntity(url(PROTEGIDA), String.class).getStatusCode().value());
    }

    @Test
    void contaDesativadaComASenhaCertaERecusadaComoCredencialErradaEContaParaOBloqueio() {
        desativar(criarConta("scit-desativada", SENHA));
        long sessoes = jdbc.queryForObject("SELECT COUNT(*) FROM sessao_admin", Long.class);

        ResponseEntity<Map> resposta = entrar("scit-desativada", SENHA);

        assertEquals(401, resposta.getStatusCode().value());
        assertEquals(INVALIDAS, resposta.getBody().get("mensagem"));
        assertEquals(1, falhasSeguidas());
        assertEquals(sessoes, jdbc.queryForObject("SELECT COUNT(*) FROM sessao_admin", Long.class));
    }

    @Test
    void sessaoAbertaDeContaDesativadaNoBancoDeixaDeValer() {
        Long conta = criarConta("scit-sessao", SENHA);
        String codigo = criarSessaoDaConta(conta);
        assertEquals(200, comCookie(codigo).getForEntity(url(PROTEGIDA), String.class).getStatusCode().value());

        desativar(conta);

        assertNaoAutenticado(comCookie(codigo).getForEntity(url(PROTEGIDA), Map.class));
        assertNaoAutenticado(comCookie(codigo).getForEntity(url(SESSAO), Map.class));
    }

    @Test
    void sessaoAntigaSemContaEInvalida() {
        String codigo = "codigo-de-sessao-anterior-a-v15";
        OffsetDateTime agora = agora();
        jdbc.update("""
                INSERT INTO sessao_admin (token_resumo, usuario, iniciada_em, expira_em, data_hora_criacao, ativo)
                VALUES (?, 'admin', ?, ?, now(), true)
                """, resumoDe(codigo), agora.minusMinutes(5), agora.plusHours(7));

        assertNaoAutenticado(comCookie(codigo).getForEntity(url(PROTEGIDA), Map.class));
        assertNaoAutenticado(comCookie(codigo).getForEntity(url(SESSAO), Map.class));
    }

    @Test
    void confirmacaoDevolveOUsuarioAtualDaConta() {
        Long conta = criarConta("scit-renomeia", SENHA);
        String codigo = codigoDoCookie(entrar("scit-renomeia", SENHA));

        jdbc.update("UPDATE conta_admin SET usuario = 'scit-renomeada' WHERE id = ?", conta);

        assertEquals("scit-renomeada", comCookie(codigo).getForObject(url(SESSAO), Map.class).get("usuario"));
        assertEquals("scit-renomeia", jdbc.queryForObject(
                "SELECT usuario FROM sessao_admin WHERE token_resumo = ?", String.class, resumoDe(codigo)));
    }
}
