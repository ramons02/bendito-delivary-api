package br.com.beneditofogao.business.sessao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Ponta a ponta das rotas da sessão (HU-013), sem a sessão da base: cenários 1, 2, 3,
 * 7 na API, 9 e 10 do guia rápido. No máximo 4 credenciais erradas por teste, para o
 * teste continuar válido com o bloqueio da História 3.
 */
class SessaoControllerIT extends AbstractIntegrationTest {

    private static final String SESSAO = "/api/v1/sessao";
    private static final String INVALIDAS = "Usuário ou senha incorretos.";
    private static final String OBRIGATORIAS = "Informe o usuário e a senha.";
    private static final String NAO_AUTENTICADO = "Faça o login para continuar.";

    private ResponseEntity<Map> entrar(TestRestTemplate cliente, String usuario, String senha) {
        Map<String, String> corpo = new LinkedHashMap<>();
        if (usuario != null) {
            corpo.put("usuario", usuario);
        }
        if (senha != null) {
            corpo.put("senha", senha);
        }
        return cliente.postForEntity(url(SESSAO), json(corpo), Map.class);
    }

    private ResponseEntity<Map> entrar(String usuario, String senha) {
        return entrar(restTemplateSemSessao(), usuario, senha);
    }

    private static HttpEntity<Object> json(Object corpo) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(corpo, cabecalhos);
    }

    /** O código do cookie {@code bf_sessao} devolvido no {@code Set-Cookie}. */
    private static String codigoDoCookie(ResponseEntity<?> resposta) {
        String cookie = resposta.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertNotNull(cookie);
        assertTrue(cookie.startsWith("bf_sessao="), cookie);
        return cookie.substring("bf_sessao=".length(), cookie.indexOf(';'));
    }

    private Map<String, Object> linhaDaSessao(String codigo) {
        return jdbc.queryForMap("""
                SELECT token_resumo, iniciada_em, expira_em, encerrada_em
                  FROM sessao_admin WHERE token_resumo = ?
                """, resumoDe(codigo));
    }

    private OffsetDateTime encerradaEm(String codigo) {
        return jdbc.queryForObject("SELECT encerrada_em FROM sessao_admin WHERE token_resumo = ?",
                OffsetDateTime.class, resumoDe(codigo));
    }

    private long sessoes() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM sessao_admin", Long.class);
    }

    private int falhasSeguidas() {
        return jdbc.queryForObject("SELECT falhas_seguidas FROM controle_login WHERE id = 1", Integer.class);
    }

    @Test
    void cenario1EntradaCorretaAbreSessaoComCookieSeguro() {
        ResponseEntity<Map> resposta = entrar("admin", SENHA_TESTE);

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals("admin", resposta.getBody().get("usuario"));
        long segundos = ((Number) resposta.getBody().get("segundosRestantes")).longValue();
        assertTrue(segundos >= 28799 && segundos <= 28800, "segundosRestantes " + segundos);
        assertEquals(2, resposta.getBody().size());

        String cookie = resposta.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertTrue(cookie.contains("Max-Age=28800"), cookie);
        assertTrue(cookie.contains("Path=/api"), cookie);
        assertTrue(cookie.contains("Secure"), cookie);
        assertTrue(cookie.contains("HttpOnly"), cookie);
        assertTrue(cookie.contains("SameSite=Strict"), cookie);
        String codigo = codigoDoCookie(resposta);
        assertEquals(43, codigo.length());

        Map<String, Object> linha = linhaDaSessao(codigo);
        String resumo = ((String) linha.get("token_resumo")).strip();
        assertEquals(64, resumo.length());
        assertNotEquals(codigo, resumo);
        OffsetDateTime iniciada = jdbc.queryForObject(
                "SELECT iniciada_em FROM sessao_admin WHERE token_resumo = ?", OffsetDateTime.class, resumo);
        OffsetDateTime expira = jdbc.queryForObject(
                "SELECT expira_em FROM sessao_admin WHERE token_resumo = ?", OffsetDateTime.class, resumo);
        assertEquals(Duration.ofHours(8), Duration.between(iniciada, expira));
        assertNull(linha.get("encerrada_em"));
        assertEquals(0, falhasSeguidas());
    }

    @Test
    void cenario1SessaoAbertaDaAcessoAoCaixaEAConfirmacao() {
        String codigo = codigoDoCookie(entrar("admin", SENHA_TESTE));

        assertEquals(200, comCookie(codigo).getForEntity(url("/api/v1/dias/atual"), Map.class)
                .getStatusCode().value());
        ResponseEntity<Map> confirmacao = comCookie(codigo).getForEntity(url(SESSAO), Map.class);
        assertEquals(200, confirmacao.getStatusCode().value());
        assertEquals("admin", confirmacao.getBody().get("usuario"));
        assertTrue(((Number) confirmacao.getBody().get("segundosRestantes")).longValue() <= 28800);
        assertNull(confirmacao.getHeaders().getFirst(HttpHeaders.SET_COOKIE));
        jdbc.execute("DELETE FROM lancamento");
        jdbc.execute("DELETE FROM dia");
    }

    @Test
    void cenario2UsuarioErradoESenhaErradaRecebemAMesmaRecusaSemCookie() {
        long antes = sessoes();
        ResponseEntity<Map> senhaErrada = entrar("admin", "senha-errada");
        ResponseEntity<Map> usuarioErrado = entrar("outro", SENHA_TESTE);

        for (ResponseEntity<Map> resposta : List.of(senhaErrada, usuarioErrado)) {
            assertEquals(401, resposta.getStatusCode().value());
            assertEquals(INVALIDAS, resposta.getBody().get("mensagem"));
            assertEquals(List.of(INVALIDAS), resposta.getBody().get("erros"));
            assertEquals(false, resposta.getBody().get("sucesso"));
            assertNull(resposta.getHeaders().getFirst(HttpHeaders.SET_COOKIE));
        }
        assertEquals(antes, sessoes());
    }

    @Test
    void cenario2UsuarioESenhaAlemDosLimitesRecebem401Sem500() {
        ResponseEntity<Map> usuarioLongo = entrar("a".repeat(61), SENHA_TESTE);
        ResponseEntity<Map> senhaLonga = entrar("admin", "s".repeat(73));

        for (ResponseEntity<Map> resposta : List.of(usuarioLongo, senhaLonga)) {
            assertEquals(401, resposta.getStatusCode().value());
            assertEquals(INVALIDAS, resposta.getBody().get("mensagem"));
        }
    }

    @Test
    void cenario3CamposEmBrancoRecebem400ComOCampoSemContarTentativa() {
        long antes = sessoes();

        assertRecusaDeCampo(entrar("", SENHA_TESTE), "usuario");
        assertRecusaDeCampo(entrar("   ", SENHA_TESTE), "usuario");
        assertRecusaDeCampo(entrar(null, ""), "usuario");
        assertRecusaDeCampo(entrar("admin", null), "senha");
        assertRecusaDeCampo(entrar("admin", ""), "senha");

        assertEquals(0, falhasSeguidas());
        assertEquals(antes, sessoes());
    }

    @Test
    void cenario3CorpoVazioOuIlegivelNuncaRecebe2xx() {
        long antes = sessoes();
        TestRestTemplate cliente = restTemplateSemSessao();

        ResponseEntity<Map> vazio = cliente.postForEntity(url(SESSAO), json(null), Map.class);
        ResponseEntity<Map> ilegivel = cliente.postForEntity(url(SESSAO), json("isto não é json"), Map.class);
        HttpHeaders semTipo = new HttpHeaders();
        semTipo.setContentType(MediaType.TEXT_PLAIN);
        ResponseEntity<Map> textoPuro = cliente.postForEntity(url(SESSAO),
                new HttpEntity<>("usuario=admin", semTipo), Map.class);

        for (ResponseEntity<Map> resposta : List.of(vazio, ilegivel, textoPuro)) {
            assertFalse(resposta.getStatusCode().is2xxSuccessful());
            assertEquals(400, resposta.getStatusCode().value());
            assertNull(resposta.getHeaders().getFirst(HttpHeaders.SET_COOKIE));
        }
        // Corpo ausente é usuário e senha ausentes; corpo que não se lê tem mensagem própria.
        assertEquals("[usuario] " + MensagensSessao.CREDENCIAIS_OBRIGATORIAS, vazio.getBody().get("message"));
        assertEquals(MensagensSessao.CORPO_INVALIDO, ilegivel.getBody().get("message"));
        assertEquals(MensagensSessao.CORPO_INVALIDO, textoPuro.getBody().get("message"));
        assertEquals(0, falhasSeguidas());
        assertEquals(antes, sessoes());
    }

    @Test
    void cenario7SairEncerraASessaoEApagaOCookie() {
        String codigo = codigoDoCookie(entrar("admin", SENHA_TESTE));

        ResponseEntity<Void> saida = comCookie(codigo).exchange(url(SESSAO), HttpMethod.DELETE, null, Void.class);

        assertEquals(204, saida.getStatusCode().value());
        String cookie = saida.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertTrue(cookie.startsWith("bf_sessao=;"), cookie);
        assertTrue(cookie.contains("Max-Age=0"), cookie);
        assertTrue(cookie.contains("Path=/api"), cookie);
        assertTrue(cookie.contains("HttpOnly"), cookie);
        assertTrue(cookie.contains("SameSite=Strict"), cookie);
        assertNotNull(encerradaEm(codigo));
        assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM sessao_admin WHERE token_resumo = ?",
                Long.class, resumoDe(codigo)));

        ResponseEntity<Map> confirmacao = comCookie(codigo).getForEntity(url(SESSAO), Map.class);
        assertEquals(401, confirmacao.getStatusCode().value());
        assertEquals(NAO_AUTENTICADO, confirmacao.getBody().get("mensagem"));
        ResponseEntity<Map> caixa = comCookie(codigo).getForEntity(url("/api/v1/dias/atual"), Map.class);
        assertEquals(401, caixa.getStatusCode().value());
        assertEquals(NAO_AUTENTICADO, caixa.getBody().get("mensagem"));
    }

    @Test
    void sairDuasVezesMantemOPrimeiroEncerramento() {
        String codigo = codigoDoCookie(entrar("admin", SENHA_TESTE));
        comCookie(codigo).exchange(url(SESSAO), HttpMethod.DELETE, null, Void.class);
        OffsetDateTime primeiro = encerradaEm(codigo);

        ResponseEntity<Void> denovo = comCookie(codigo).exchange(url(SESSAO), HttpMethod.DELETE, null, Void.class);

        assertEquals(204, denovo.getStatusCode().value());
        assertEquals(primeiro, encerradaEm(codigo));
    }

    @Test
    void sairSemCookieOuComSessaoVencidaRecebe204() {
        ResponseEntity<Void> semCookie = restTemplateSemSessao()
                .exchange(url(SESSAO), HttpMethod.DELETE, null, Void.class);
        assertEquals(204, semCookie.getStatusCode().value());
        assertTrue(semCookie.getHeaders().getFirst(HttpHeaders.SET_COOKIE).contains("Max-Age=0"));

        OffsetDateTime agora = agora();
        String vencida = criarSessao(agora.minusHours(9), agora.minusHours(1));
        ResponseEntity<Void> comVencida = comCookie(vencida).exchange(url(SESSAO), HttpMethod.DELETE, null,
                Void.class);
        assertEquals(204, comVencida.getStatusCode().value());
        assertNull(encerradaEm(vencida));
    }

    @Test
    void confirmarSemCookieOuComCodigoInventadoRecebe401() {
        for (TestRestTemplate cliente : List.of(restTemplateSemSessao(), comCookie("codigo-inventado"))) {
            ResponseEntity<Map> resposta = cliente.getForEntity(url(SESSAO), Map.class);
            assertEquals(401, resposta.getStatusCode().value());
            assertEquals(NAO_AUTENTICADO, resposta.getBody().get("mensagem"));
            assertEquals(List.of(NAO_AUTENTICADO), resposta.getBody().get("erros"));
        }
    }

    @Test
    void cenario9UsuarioSemDiferenciarMaiusculasNemEspacosESenhaExata() {
        assertEquals(200, entrar("  ADMIN ", SENHA_TESTE).getStatusCode().value());

        String trocada = Character.toUpperCase(SENHA_TESTE.charAt(0)) + SENHA_TESTE.substring(1);
        ResponseEntity<Map> recusa = entrar("admin", trocada);
        assertEquals(401, recusa.getStatusCode().value());
        assertEquals(INVALIDAS, recusa.getBody().get("mensagem"));
    }

    @Test
    void cenario10CadaAparelhoTemASuaSessao() {
        String computador = codigoDoCookie(entrar("admin", SENHA_TESTE));
        String celular = codigoDoCookie(entrar("admin", SENHA_TESTE));
        assertNotEquals(computador, celular);

        comCookie(celular).exchange(url(SESSAO), HttpMethod.DELETE, null, Void.class);

        assertNotNull(encerradaEm(celular));
        assertNull(encerradaEm(computador));
        assertEquals(200, comCookie(computador).getForEntity(url(SESSAO), Map.class).getStatusCode().value());

        ResponseEntity<Map> novaEntrada = entrar(comCookie(computador), "admin", SENHA_TESTE);
        String novo = codigoDoCookie(novaEntrada);

        assertNotEquals(computador, novo);
        assertNotNull(encerradaEm(computador));
        assertNull(encerradaEm(novo));
        assertEquals(401, comCookie(computador).getForEntity(url(SESSAO), Map.class).getStatusCode().value());
        assertEquals(200, comCookie(novo).getForEntity(url(SESSAO), Map.class).getStatusCode().value());
    }

    private static void assertRecusaDeCampo(ResponseEntity<Map> resposta, String campo) {
        assertEquals(400, resposta.getStatusCode().value());
        assertEquals("[" + campo + "] " + OBRIGATORIAS, resposta.getBody().get("message"));
        assertNull(resposta.getHeaders().getFirst(HttpHeaders.SET_COOKIE));
    }
}
