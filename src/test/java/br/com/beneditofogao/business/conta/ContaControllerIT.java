package br.com.beneditofogao.business.conta;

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
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.json.JsonMapper;

/**
 * Seção Contas pela API real (HU-024, cenários 7 a 10 do guia rápido), com a sessão da conta
 * {@code admin} da base. Só contas criadas pelo teste, com o prefixo {@code ccit-}, no máximo oito;
 * a conta {@code admin} nunca é alterada.
 */
class ContaControllerIT extends AbstractIntegrationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String CONTAS = "/api/v1/contas";
    private static final String SENHA = "senha-inicial-1";
    private static final String NOVA = "senha-nova-123";
    private static final String NAO_ENCONTRADA = "Conta não encontrada.";

    private ResponseEntity<String> chamar(TestRestTemplate cliente, HttpMethod metodo, String caminho, String corpo) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return cliente.exchange(url(caminho), metodo, new HttpEntity<>(corpo, cabecalhos), String.class);
    }

    private ResponseEntity<String> chamar(HttpMethod metodo, String caminho, String corpo) {
        return chamar(restTemplate, metodo, caminho, corpo);
    }

    private static Map<?, ?> objeto(ResponseEntity<String> resposta) {
        return JSON.readValue(resposta.getBody(), Map.class);
    }

    private List<Map<?, ?>> lista() {
        ResponseEntity<String> resposta = chamar(HttpMethod.GET, CONTAS, null);
        assertEquals(200, resposta.getStatusCode().value());
        return JSON.readValue(resposta.getBody(), List.class);
    }

    private Map<?, ?> daLista(String usuario) {
        return lista().stream().filter(c -> usuario.equals(c.get("usuario"))).findFirst().orElseThrow();
    }

    private static String senhas(String senha, String confirmacao) {
        return JSON.writeValueAsString(Map.of("senha", senha, "confirmacao", confirmacao));
    }

    private ResponseEntity<String> entrar(String usuario, String senha) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return restTemplateSemSessao().postForEntity(url("/api/v1/sessao"),
                new HttpEntity<>(Map.of("usuario", usuario, "senha", senha), cabecalhos), String.class);
    }

    private int confirmar(String codigo) {
        return comCookie(codigo).getForEntity(url("/api/v1/sessao"), String.class).getStatusCode().value();
    }

    private long contas() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM conta_admin", Long.class);
    }

    private OffsetDateTime encerradaEm(String codigo) {
        return jdbc.queryForObject("SELECT encerrada_em FROM sessao_admin WHERE token_resumo = ?",
                OffsetDateTime.class, resumoDe(codigo));
    }

    @Test
    void listaTodasAsContasSemSenhaComSituacaoUltimoAcessoEContaPropria() {
        criarConta("ccit-lista", SENHA);

        List<Map<?, ?>> contas = lista();

        Map<?, ?> nova = daLista("ccit-lista");
        assertEquals(Boolean.TRUE, nova.get("ativa"));
        assertNull(nova.get("ultimoAcesso"));
        assertEquals(Boolean.FALSE, nova.get("propria"));
        assertEquals(Boolean.TRUE, daLista("admin").get("propria"));
        assertEquals(1, contas.stream().filter(c -> Boolean.TRUE.equals(c.get("propria"))).count());
        for (Map<?, ?> conta : contas) {
            assertEquals(List.of("ativa", "id", "propria", "ultimoAcesso", "usuario"),
                    conta.keySet().stream().map(Object::toString).sorted().toList());
        }
        assertFalse(chamar(HttpMethod.GET, CONTAS, null).getBody().contains("$2a$"));

        ResponseEntity<String> entrada = entrar("ccit-lista", SENHA);
        assertEquals(200, entrada.getStatusCode().value());
        OffsetDateTime iniciada = jdbc.queryForObject(
                "SELECT MAX(iniciada_em) FROM sessao_admin WHERE conta_id = ?", OffsetDateTime.class,
                idDaConta("ccit-lista"));
        assertEquals(iniciada.toInstant(),
                OffsetDateTime.parse(daLista("ccit-lista").get("ultimoAcesso").toString()).toInstant());
    }

    @Test
    void criaAContaEElaEntraERecusaOUsuarioRepetido() {
        long antes = contas();

        ResponseEntity<String> criada = chamar(HttpMethod.POST, CONTAS,
                JSON.writeValueAsString(Map.of("usuario", "  CCIT-Ana ", "senha", SENHA, "confirmacao", SENHA)));

        assertEquals(201, criada.getStatusCode().value());
        Map<?, ?> corpo = objeto(criada);
        assertEquals("ccit-ana", corpo.get("usuario"));
        assertEquals(Boolean.TRUE, corpo.get("ativa"));
        assertNull(corpo.get("ultimoAcesso"));
        assertEquals(Boolean.FALSE, corpo.get("propria"));
        assertEquals(idDaConta("ccit-ana").intValue(), ((Number) corpo.get("id")).intValue());
        assertEquals(200, entrar("ccit-ana", SENHA).getStatusCode().value());

        ResponseEntity<String> repetida = chamar(HttpMethod.POST, CONTAS,
                JSON.writeValueAsString(Map.of("usuario", "ccit-ana", "senha", SENHA, "confirmacao", SENHA)));

        assertEquals(400, repetida.getStatusCode().value());
        assertEquals("[usuario] Este usuário já está em uso.", objeto(repetida).get("message"));
        assertEquals(antes + 1, contas());
    }

    @Test
    void redefinirASenhaEncerraASessaoAbertaEAEntradaPassaAUsarANova() {
        Long conta = criarConta("ccit-redef", SENHA);
        String sessao = criarSessaoDaConta(conta);

        ResponseEntity<String> resposta = chamar(HttpMethod.PUT, CONTAS + "/" + conta + "/senha", senhas(NOVA, NOVA));

        assertEquals(204, resposta.getStatusCode().value());
        assertEquals(401, confirmar(sessao));
        assertNotNull(encerradaEm(sessao));
        assertEquals(401, entrar("ccit-redef", SENHA).getStatusCode().value());
        assertEquals(200, entrar("ccit-redef", NOVA).getStatusCode().value());
    }

    @Test
    void desativarEncerraNaHoraASessaoAbertaEAEntradaRecusa() {
        Long conta = criarConta("ccit-desat", SENHA);
        String sessao = criarSessaoDaConta(conta);

        ResponseEntity<String> resposta = chamar(HttpMethod.POST, CONTAS + "/" + conta + "/desativacao", null);

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(Boolean.FALSE, objeto(resposta).get("ativa"));
        assertEquals("ccit-desat", objeto(resposta).get("usuario"));
        assertNotNull(encerradaEm(sessao));
        ResponseEntity<String> proxima = comCookie(sessao).getForEntity(url("/api/v1/itens-cardapio"), String.class);
        assertEquals(401, proxima.getStatusCode().value());
        ResponseEntity<String> entrada = entrar("ccit-desat", SENHA);
        assertEquals(401, entrada.getStatusCode().value());
        assertEquals("Usuário ou senha incorretos.", objeto(entrada).get("mensagem"));

        ResponseEntity<String> deNovo = chamar(HttpMethod.POST, CONTAS + "/" + conta + "/desativacao", "{\"x\":1}");
        assertEquals(200, deNovo.getStatusCode().value());
        assertEquals(Boolean.FALSE, objeto(deNovo).get("ativa"));
    }

    @Test
    void reativarDevolveAContaAtivaEElaEntra() {
        Long conta = criarConta("ccit-reat", SENHA);
        jdbc.update("UPDATE conta_admin SET ativo = false WHERE id = ?", conta);

        ResponseEntity<String> resposta = chamar(HttpMethod.POST, CONTAS + "/" + conta + "/reativacao", null);

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(Boolean.TRUE, objeto(resposta).get("ativa"));
        assertEquals(200, entrar("ccit-reat", SENHA).getStatusCode().value());
        assertEquals(200, chamar(HttpMethod.POST, CONTAS + "/" + conta + "/reativacao", null).getStatusCode().value());
    }

    @Test
    void propriaContaERecusadaCom422NasDuasAcoes() {
        Long admin = idDaConta(USUARIO_TESTE);
        Map<String, Object> antes = jdbc.queryForMap("SELECT * FROM conta_admin WHERE id = ?", admin);

        ResponseEntity<String> desativar = chamar(HttpMethod.POST, CONTAS + "/" + admin + "/desativacao", null);
        ResponseEntity<String> redefinir = chamar(HttpMethod.PUT, CONTAS + "/" + admin + "/senha", senhas(NOVA, NOVA));

        assertEquals(422, desativar.getStatusCode().value());
        assertEquals("Você não pode desativar a sua própria conta.", objeto(desativar).get("message"));
        assertEquals(422, redefinir.getStatusCode().value());
        assertEquals("Para trocar a sua senha, use Minha conta.", objeto(redefinir).get("message"));
        assertEquals(antes, jdbc.queryForMap("SELECT * FROM conta_admin WHERE id = ?", admin));
        assertEquals(200, confirmar(codigoSessao));
    }

    @Test
    void idForaDoFormatoOuInexistenteRecebe404() {
        for (String id : List.of("abc", "-1", "+3", "٣", "99999999999999999999", "999999")) {
            for (ResponseEntity<String> resposta : List.of(
                    chamar(HttpMethod.PUT, CONTAS + "/" + id + "/senha", senhas(NOVA, NOVA)),
                    chamar(HttpMethod.POST, CONTAS + "/" + id + "/desativacao", null),
                    chamar(HttpMethod.POST, CONTAS + "/" + id + "/reativacao", null))) {
                assertEquals(404, resposta.getStatusCode().value(), id);
                assertEquals(NAO_ENCONTRADA, objeto(resposta).get("mensagem"), id);
            }
        }
        // O formato do id é conferido antes do corpo; com o id no formato, o corpo antes da existência.
        assertEquals(404, chamar(HttpMethod.PUT, CONTAS + "/abc/senha", "{isto não é json").getStatusCode().value());
        ResponseEntity<String> corpoAntes = chamar(HttpMethod.PUT, CONTAS + "/999999/senha", "{isto não é json");
        assertEquals(400, corpoAntes.getStatusCode().value());
        assertEquals("Não foi possível ler o pedido.", objeto(corpoAntes).get("message"));
        assertEquals(400, chamar(HttpMethod.PUT, CONTAS + "/999999/senha", "{}").getStatusCode().value());
    }

    @Test
    void contaDesativadaComASenhaRedefinidaEReativadaEntraComANovaSemApagarNada() {
        Long conta = criarConta("ccit-volta", SENHA);
        long antes = contas();

        assertEquals(200, chamar(HttpMethod.POST, CONTAS + "/" + conta + "/desativacao", null).getStatusCode().value());
        assertEquals(204, chamar(HttpMethod.PUT, CONTAS + "/0" + conta + "/senha", senhas(NOVA, NOVA))
                .getStatusCode().value());
        assertEquals(401, entrar("ccit-volta", NOVA).getStatusCode().value());
        assertEquals(200, chamar(HttpMethod.POST, CONTAS + "/" + conta + "/reativacao", null).getStatusCode().value());

        assertEquals(401, entrar("ccit-volta", SENHA).getStatusCode().value());
        assertEquals(200, entrar("ccit-volta", NOVA).getStatusCode().value());
        assertEquals(antes, contas());
        assertTrue(contas() >= 2);
    }

    @Test
    void corpoIlegivelEOutrosMetodosSaoRecusados() {
        ResponseEntity<String> criar = chamar(HttpMethod.POST, CONTAS, "{isto não é json");
        assertEquals(400, criar.getStatusCode().value());
        assertEquals("Não foi possível ler o pedido.", objeto(criar).get("message"));

        Long conta = idDaConta(USUARIO_TESTE);
        long antes = contas();
        for (ResponseEntity<String> resposta : List.of(
                chamar(HttpMethod.DELETE, CONTAS, null),
                chamar(HttpMethod.DELETE, CONTAS + "/" + conta, null),
                chamar(HttpMethod.PATCH, CONTAS + "/" + conta + "/desativacao", null),
                chamar(HttpMethod.GET, CONTAS + "/" + conta + "/senha", null))) {
            assertFalse(resposta.getStatusCode().is2xxSuccessful(), resposta.toString());
        }
        assertEquals(antes, contas());
    }
}
