package br.com.beneditofogao.business.conta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.json.JsonMapper;

/**
 * Minha conta pela API real (HU-024, cenários 4, 5 e 6 do guia rápido). Só contas criadas pelo
 * teste, com o prefixo {@code mcit-}: a conta {@code admin} nunca é alterada.
 */
class MinhaContaControllerIT extends AbstractIntegrationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String SENHA_ROTA = "/api/v1/minha-conta/senha";
    private static final String USUARIO_ROTA = "/api/v1/minha-conta/usuario";
    private static final String SENHA = "senha-inicial-1";
    private static final String NOVA = "senha-nova-123";

    private ResponseEntity<String> put(TestRestTemplate cliente, String caminho, String corpo) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return cliente.exchange(url(caminho), HttpMethod.PUT, new HttpEntity<>(corpo, cabecalhos), String.class);
    }

    private static Map<?, ?> corpo(ResponseEntity<String> resposta) {
        return JSON.readValue(resposta.getBody(), Map.class);
    }

    private static String trocaSenha(String atual, String nova, String confirmacao) {
        return JSON.writeValueAsString(Map.of("senhaAtual", atual, "senhaNova", nova, "confirmacao", confirmacao));
    }

    private static String trocaUsuario(String atual, String usuario) {
        return JSON.writeValueAsString(Map.of("senhaAtual", atual, "usuario", usuario));
    }

    private int entrar(String usuario, String senha) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return restTemplateSemSessao().postForEntity(url("/api/v1/sessao"),
                new HttpEntity<>(Map.of("usuario", usuario, "senha", senha), cabecalhos), String.class)
                .getStatusCode().value();
    }

    private int confirmar(String codigo) {
        return comCookie(codigo).getForEntity(url("/api/v1/sessao"), String.class).getStatusCode().value();
    }

    private Map<String, Object> linhaDaConta(Long id) {
        return jdbc.queryForMap("SELECT usuario, senha_resumo, ativo FROM conta_admin WHERE id = ?", id);
    }

    private int falhasSeguidas() {
        return jdbc.queryForObject("SELECT falhas_seguidas FROM controle_login WHERE id = 1", Integer.class);
    }

    private static void assertCampo(ResponseEntity<String> resposta, String mensagem) {
        assertEquals(400, resposta.getStatusCode().value(), resposta.getBody());
        Map<?, ?> corpo = corpo(resposta);
        assertEquals(mensagem, corpo.get("message"));
        assertEquals("WARNING", corpo.get("severity"));
        assertEquals(400, corpo.get("status"));
    }

    @Test
    void trocaDaSenhaMantemASessaoEmUsoEEncerraAsOutras() {
        Long conta = criarConta("mcit-senha", SENHA);
        String emUso = criarSessaoDaConta(conta);
        String outra = criarSessaoDaConta(conta);

        ResponseEntity<String> resposta = put(comCookie(emUso), SENHA_ROTA, trocaSenha(SENHA, NOVA, NOVA));

        assertEquals(204, resposta.getStatusCode().value());
        assertEquals(200, confirmar(emUso));
        assertEquals(401, confirmar(outra));
        assertNotNull(jdbc.queryForObject("SELECT encerrada_em FROM sessao_admin WHERE token_resumo = ?",
                OffsetDateTime.class, resumoDe(outra)));
        assertEquals(401, entrar("mcit-senha", SENHA));
        assertEquals(200, entrar("mcit-senha", NOVA));
    }

    @Test
    void recusasDeCampoTemOCorpoDoContratoENaoMudamNada() {
        Long conta = criarConta("mcit-campos", SENHA);
        String sessao = criarSessaoDaConta(conta);
        Map<String, Object> antes = linhaDaConta(conta);

        assertCampo(put(comCookie(sessao), SENHA_ROTA, "{}"), "[senhaAtual] Informe a senha atual.");
        assertCampo(put(comCookie(sessao), SENHA_ROTA, trocaSenha(SENHA, "", "")), "[senhaNova] Informe a senha.");
        assertCampo(put(comCookie(sessao), SENHA_ROTA, trocaSenha(SENHA, "curta1", "curta1")),
                "[senhaNova] A senha precisa ter ao menos 8 caracteres.");
        assertCampo(put(comCookie(sessao), SENHA_ROTA, trocaSenha(SENHA, "s".repeat(73), "s".repeat(73))),
                "[senhaNova] A senha é longa demais.");
        assertCampo(put(comCookie(sessao), SENHA_ROTA, trocaSenha(SENHA, NOVA, NOVA + "x")),
                "[confirmacao] A confirmação precisa ser igual à senha.");
        assertCampo(put(comCookie(sessao), SENHA_ROTA, trocaSenha(SENHA, SENHA, SENHA)),
                "[senhaNova] A senha nova precisa ser diferente da atual.");
        assertCampo(put(comCookie(sessao), USUARIO_ROTA, trocaUsuario(SENHA, "   ")), "[usuario] Informe o usuário.");
        assertCampo(put(comCookie(sessao), USUARIO_ROTA, trocaUsuario(SENHA, "u".repeat(61))),
                "[usuario] O usuário pode ter no máximo 60 caracteres.");
        assertCampo(put(comCookie(sessao), USUARIO_ROTA, trocaUsuario("", "outro")),
                "[senhaAtual] Informe a senha atual.");

        assertEquals(antes, linhaDaConta(conta));
        assertEquals(0, falhasSeguidas());
        assertEquals(200, confirmar(sessao));
    }

    @Test
    void senhaAtualErradaRespondeNoCampoEContaParaOBloqueio() {
        Long conta = criarConta("mcit-errada", SENHA);
        String sessao = criarSessaoDaConta(conta);
        Map<String, Object> antes = linhaDaConta(conta);

        assertCampo(put(comCookie(sessao), SENHA_ROTA, trocaSenha("senha-errada", NOVA, NOVA)),
                "[senhaAtual] Senha atual incorreta.");
        assertEquals(1, falhasSeguidas());
        assertCampo(put(comCookie(sessao), USUARIO_ROTA, trocaUsuario("senha-errada", "mcit-outro-nome")),
                "[senhaAtual] Senha atual incorreta.");
        assertEquals(2, falhasSeguidas());

        assertEquals(antes, linhaDaConta(conta));
        assertEquals(200, confirmar(sessao));
    }

    @Test
    void quintaErradaBloqueiaEDuranteOBloqueioASenhaCertaERecusadaSemZerar() {
        Long conta = criarConta("mcit-bloqueio", SENHA);
        String sessao = criarSessaoDaConta(conta);
        Map<String, Object> antes = linhaDaConta(conta);
        for (int i = 1; i <= 4; i++) {
            assertCampo(put(comCookie(sessao), SENHA_ROTA, trocaSenha("senha-errada", NOVA, NOVA)),
                    "[senhaAtual] Senha atual incorreta.");
        }

        ResponseEntity<String> quinta = put(comCookie(sessao), SENHA_ROTA, trocaSenha("senha-errada", NOVA, NOVA));

        assertEquals(429, quinta.getStatusCode().value());
        assertEquals("30", quinta.getHeaders().getFirst(HttpHeaders.RETRY_AFTER));
        assertEquals("Muitas tentativas erradas. Tente de novo em instantes.", corpo(quinta).get("mensagem"));
        OffsetDateTime fim = jdbc.queryForObject("SELECT bloqueado_ate FROM controle_login WHERE id = 1",
                OffsetDateTime.class);
        assertNotNull(fim);

        ResponseEntity<String> certa = put(comCookie(sessao), SENHA_ROTA, trocaSenha(SENHA, NOVA, NOVA));
        ResponseEntity<String> usuario = put(comCookie(sessao), USUARIO_ROTA, trocaUsuario(SENHA, "mcit-outro-nome"));

        assertEquals(429, certa.getStatusCode().value());
        assertEquals(429, usuario.getStatusCode().value());
        long segundos = Long.parseLong(certa.getHeaders().getFirst(HttpHeaders.RETRY_AFTER));
        assertEquals(true, segundos >= 1 && segundos <= 30, String.valueOf(segundos));
        assertEquals(fim, jdbc.queryForObject("SELECT bloqueado_ate FROM controle_login WHERE id = 1",
                OffsetDateTime.class));
        assertEquals(0, falhasSeguidas());
        assertEquals(antes, linhaDaConta(conta));
        assertEquals(200, confirmar(sessao));
    }

    @Test
    void trocaDoUsuarioRecusaOIgualEOEmUsoEDepoisGravaEEncerraAsOutrasSessoes() {
        Long conta = criarConta("mcit-um", SENHA);
        criarConta("mcit-outro", SENHA);
        String emUso = criarSessaoDaConta(conta);
        String outra = criarSessaoDaConta(conta);
        Map<String, Object> antes = linhaDaConta(conta);

        assertCampo(put(comCookie(emUso), USUARIO_ROTA, trocaUsuario(SENHA, "MCIT-UM")),
                "[usuario] Informe um usuário diferente do atual.");
        assertCampo(put(comCookie(emUso), USUARIO_ROTA, trocaUsuario(SENHA, "mcit-outro")),
                "[usuario] Este usuário já está em uso.");
        assertCampo(put(comCookie(emUso), USUARIO_ROTA, trocaUsuario(SENHA, "Admin")),
                "[usuario] Este usuário já está em uso.");
        assertEquals(antes, linhaDaConta(conta));
        assertEquals(200, confirmar(outra));

        ResponseEntity<String> resposta = put(comCookie(emUso), USUARIO_ROTA, trocaUsuario(SENHA, "  MCIT-Novo "));

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(Map.of("usuario", "mcit-novo"), corpo(resposta));
        assertEquals("mcit-novo", linhaDaConta(conta).get("usuario"));
        assertEquals(401, confirmar(outra));
        assertEquals("mcit-novo", comCookie(emUso).getForObject(url("/api/v1/sessao"), Map.class).get("usuario"));
        assertEquals(401, entrar("mcit-um", SENHA));
        assertEquals(200, entrar("mcit-novo", SENHA));
    }

    @Test
    void corpoIlegivelRecebe400SemMudarNada() {
        Long conta = criarConta("mcit-corpo", SENHA);
        String sessao = criarSessaoDaConta(conta);
        Map<String, Object> antes = linhaDaConta(conta);

        for (String rota : List.of(SENHA_ROTA, USUARIO_ROTA)) {
            ResponseEntity<String> resposta = put(comCookie(sessao), rota, "{isto não é json");
            assertEquals(400, resposta.getStatusCode().value());
            assertEquals("Não foi possível ler o pedido.", corpo(resposta).get("message"));
            ResponseEntity<String> semCorpo = put(comCookie(sessao), rota, null);
            assertEquals(400, semCorpo.getStatusCode().value());
        }

        assertEquals(antes, linhaDaConta(conta));
        assertEquals(0, falhasSeguidas());
    }

    @Test
    void contaDesativadaNoMeioRecebe401() {
        Long conta = criarConta("mcit-desativada", SENHA);
        String sessao = criarSessaoDaConta(conta);
        jdbc.update("UPDATE conta_admin SET ativo = false WHERE id = ?", conta);

        ResponseEntity<String> resposta = put(comCookie(sessao), SENHA_ROTA, trocaSenha(SENHA, NOVA, NOVA));

        assertEquals(401, resposta.getStatusCode().value());
        assertEquals("Faça o login para continuar.", corpo(resposta).get("mensagem"));
    }
}
