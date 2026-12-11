package br.com.beneditofogao.core.exceptions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.conta.MensagensConta;
import br.com.beneditofogao.business.marca.MensagensMarca;
import br.com.beneditofogao.business.sessao.MensagensSessao;
import br.com.beneditofogao.business.sessao.SessaoController;
import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Regressão do corpo ilegível: com sessão válida, um JSON quebrado, um texto que não é JSON
 * ou um campo com tipo errado respondia {@code 500} com a pilha inteira no log. Agora as rotas
 * sem tratador próprio respondem {@code 400} pelo {@link GlobalExceptionHandler}, sem gravar
 * nada, e a entrada, Minha conta e a marca continuam com as mensagens próprias.
 *
 * <p>O mesmo valia para o corpo enviado com tipo de conteúdo diferente de JSON, como
 * {@code text/plain}: as rotas sem tratador próprio respondiam {@code 500}. Agora respondem
 * {@code 400} com a mesma mensagem, como a entrada, Minha conta, as contas e a marca.
 */
@ExtendWith(OutputCaptureExtension.class)
class CorpoIlegivelIT extends AbstractIntegrationTest {

    private static final String JSON_QUEBRADO = "{\"tipo\":\"VENDA\",\"valor\":";
    private static final String NAO_JSON = "isto não é json";
    private static final String VALOR_COMO_OBJETO =
            "{\"tipo\":\"VENDA\",\"valor\":{\"reais\":10},\"canal\":\"WHATSAPP_BALCAO\","
                    + "\"formaPagamento\":\"PIX\",\"descricao\":\"conteudo-sigiloso\"}";

    private static final String VENDA_VALIDA =
            "{\"tipo\":\"VENDA\",\"valor\":\"10.00\",\"canal\":\"WHATSAPP_BALCAO\","
                    + "\"formaPagamento\":\"PIX\",\"descricao\":\"conteudo-sigiloso\"}";

    private Long diaId;

    @BeforeEach
    void abrirDia() {
        Map dia = restTemplate.getForEntity(url("/api/v1/dias/atual"), Map.class).getBody();
        assertNotNull(dia);
        diaId = ((Number) dia.get("id")).longValue();
    }

    @Test
    void lancamentoComJsonQuebradoRecebe400SemGravarESemPilhaNoLog(CapturedOutput saida) {
        Map<String, Long> antes = contagens();

        var resposta = enviar(restTemplate, HttpMethod.POST, lancamentos(), JSON_QUEBRADO);

        assertRecusaGenerica(resposta);
        assertEquals(antes, contagens());
        String log = saida.getAll();
        assertTrue(log.contains("Corpo ilegível recusado em POST /api/v1/dias/" + diaId + "/lancamentos"), log);
        assertFalse(log.contains("Erro interno não tratado"), log);
        assertFalse(log.contains("HttpMessageNotReadableException"), log);
    }

    @Test
    void lancamentoComTextoQueNaoEJsonRecebe400SemGravar() {
        Map<String, Long> antes = contagens();

        assertRecusaGenerica(enviar(restTemplate, HttpMethod.POST, lancamentos(), NAO_JSON));
        assertEquals(antes, contagens());
    }

    @Test
    void lancamentoComCampoDeTipoErradoRecebe400SemGravarESemOCorpoNoLog(CapturedOutput saida) {
        Map<String, Long> antes = contagens();

        assertRecusaGenerica(enviar(restTemplate, HttpMethod.POST, lancamentos(), VALOR_COMO_OBJETO));
        assertEquals(antes, contagens());
        assertFalse(saida.getAll().contains("conteudo-sigiloso"));
    }

    @Test
    void pedidoComJsonQuebradoRecebe400SemGravar() {
        Map<String, Long> antes = contagens();

        var resposta = enviar(restTemplate, HttpMethod.POST, "/api/v1/dias/" + diaId + "/pedidos",
                "{\"cliente\":\"Ana\",\"itens\":[");

        assertRecusaGenerica(resposta);
        assertEquals(antes, contagens());
    }

    @Test
    void itemDoCardapioComJsonQuebradoRecebe400SemGravar() {
        Map<String, Long> antes = contagens();

        assertRecusaGenerica(enviar(restTemplate, HttpMethod.POST, "/api/v1/itens-cardapio", "{\"nome\":"));
        assertEquals(antes, contagens());
    }

    @Test
    void semSessaoOCorpoIlegivelContinuaRecebendo401() {
        var resposta = enviar(restTemplateSemSessao(), HttpMethod.POST, lancamentos(), JSON_QUEBRADO);

        assertEquals(401, resposta.getStatusCode().value());
    }

    @Test
    void entradaMinhaContaEMarcaMantemAsMensagensProprias() {
        assertRecusaPropria(enviar(restTemplateSemSessao(), HttpMethod.POST, SessaoController.CAMINHO,
                JSON_QUEBRADO), MensagensSessao.CORPO_INVALIDO);
        assertRecusaPropria(enviar(restTemplate, HttpMethod.PUT, "/api/v1/minha-conta/senha", JSON_QUEBRADO),
                MensagensConta.CORPO_INVALIDO);
        assertRecusaPropria(enviar(restTemplate, HttpMethod.PUT, "/api/v1/marca", JSON_QUEBRADO),
                MensagensMarca.CORPO_INVALIDO_MARCA);
    }

    @Test
    void lancamentoEmTextoSimplesRecebe400SemGravarESemPilhaNoLog(CapturedOutput saida) {
        Map<String, Long> antes = contagens();

        var resposta = enviar(restTemplate, HttpMethod.POST, lancamentos(), VENDA_VALIDA, MediaType.TEXT_PLAIN);

        assertRecusaGenerica(resposta);
        assertEquals(antes, contagens());
        String log = saida.getAll();
        assertTrue(log.contains("Tipo de conteúdo não suportado recusado em POST /api/v1/dias/" + diaId
                + "/lancamentos"), log);
        assertFalse(log.contains("Erro interno não tratado"), log);
        assertFalse(log.contains("HttpMediaTypeNotSupportedException"), log);
        assertFalse(log.contains("conteudo-sigiloso"), log);
    }

    @Test
    void itemDoCardapioEPedidoEmTextoSimplesRecebem400SemGravar() {
        Map<String, Long> antes = contagens();

        assertRecusaGenerica(enviar(restTemplate, HttpMethod.POST, "/api/v1/itens-cardapio",
                "{\"nome\":\"Marmita\",\"preco\":\"20.00\"}", MediaType.TEXT_PLAIN));
        assertRecusaGenerica(enviar(restTemplate, HttpMethod.POST, "/api/v1/dias/" + diaId + "/pedidos",
                "{\"cliente\":\"Ana\"}", MediaType.TEXT_PLAIN));
        assertEquals(antes, contagens());
    }

    @Test
    void semSessaoOTextoSimplesContinuaRecebendo401() {
        var resposta = enviar(restTemplateSemSessao(), HttpMethod.POST, lancamentos(), VENDA_VALIDA,
                MediaType.TEXT_PLAIN);

        assertEquals(401, resposta.getStatusCode().value());
    }

    @Test
    void entradaMinhaContaContasEMarcaMantemAsMensagensPropriasParaTextoSimples() {
        assertRecusaPropria(enviar(restTemplateSemSessao(), HttpMethod.POST, SessaoController.CAMINHO, "{}",
                MediaType.TEXT_PLAIN), MensagensSessao.CORPO_INVALIDO);
        assertRecusaPropria(enviar(restTemplate, HttpMethod.PUT, "/api/v1/minha-conta/senha", "{}",
                MediaType.TEXT_PLAIN), MensagensConta.CORPO_INVALIDO);
        assertRecusaPropria(enviar(restTemplate, HttpMethod.POST, "/api/v1/contas", "{}",
                MediaType.TEXT_PLAIN), MensagensConta.CORPO_INVALIDO);
        assertRecusaPropria(enviar(restTemplate, HttpMethod.PUT, "/api/v1/marca", "{}",
                MediaType.TEXT_PLAIN), MensagensMarca.CORPO_INVALIDO_MARCA);
    }

    private void assertRecusaGenerica(ResponseEntity<Map> resposta) {
        assertEquals(400, resposta.getStatusCode().value());
        Map corpo = resposta.getBody();
        assertNotNull(corpo);
        assertEquals(Boolean.FALSE, corpo.get("sucesso"));
        assertEquals(GlobalExceptionHandler.CORPO_ILEGIVEL, corpo.get("mensagem"));
        assertEquals(List.of(GlobalExceptionHandler.CORPO_ILEGIVEL), corpo.get("erros"));
        assertTrue(corpo.containsKey("dados"));
        assertNull(corpo.get("dados"));
    }

    private void assertRecusaPropria(ResponseEntity<Map> resposta, String mensagem) {
        assertEquals(400, resposta.getStatusCode().value());
        Map corpo = resposta.getBody();
        assertNotNull(corpo);
        assertEquals(mensagem, corpo.get("message"));
        assertFalse(corpo.containsKey("mensagem"));
    }

    private ResponseEntity<Map> enviar(TestRestTemplate cliente, HttpMethod metodo, String caminho, String corpo) {
        return enviar(cliente, metodo, caminho, corpo, MediaType.APPLICATION_JSON);
    }

    private ResponseEntity<Map> enviar(TestRestTemplate cliente, HttpMethod metodo, String caminho, String corpo,
                                       MediaType tipo) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(tipo);
        return cliente.exchange(url(caminho), metodo, new HttpEntity<>(corpo, cabecalhos), Map.class);
    }

    private String lancamentos() {
        return "/api/v1/dias/" + diaId + "/lancamentos";
    }

    private Map<String, Long> contagens() {
        return Map.of(
                "dia", contar("dia"),
                "lancamento", contar("lancamento"),
                "pedido", contar("pedido"),
                "item_pedido", contar("item_pedido"),
                "item_cardapio", contar("item_cardapio"));
    }

    private long contar(String tabela) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela, Long.class);
    }
}
