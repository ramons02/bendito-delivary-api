package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import br.com.beneditofogao.business.dia.DiaMensagens;
import br.com.beneditofogao.business.lancamento.MensagensLancamento;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** Cenário 10 do guia rápido: recusas da API, sem gravar nada. */
class PedidoRecusasIT extends PedidoIntegrationTestBase {

    private Long dia;
    private List<Map<String, Object>> antes;

    private void preparar() {
        dia = diaAtual();
        antes = fotografia();
    }

    private void recusa(Consumer<Map<String, Object>> mudanca, String esperado) {
        Map<String, Object> corpo = pedidoDoContrato();
        mudanca.accept(corpo);
        assertRecusaCampo(registrarComErro(dia, corpo), esperado);
        assertEquals(antes, fotografia(), esperado);
    }

    @Test
    void cadaMensagemDeCampoDoContrato() {
        preparar();
        recusa(c -> c.remove("cliente"), "[cliente] Informe o nome do cliente.");
        recusa(c -> c.put("cliente", "   "), "[cliente] Informe o nome do cliente.");
        recusa(c -> c.put("cliente", "a".repeat(61)), "[cliente] O nome do cliente deve ter no máximo 60 caracteres.");
        recusa(c -> c.put("telefone", "(91) 98888-7777"), "[telefone] Informe o telefone com DDD, 10 ou 11 números.");
        recusa(c -> c.remove("itens"), "[itens] Adicione ao menos um item ao pedido.");
        recusa(c -> c.put("itens", List.of()), "[itens] Adicione ao menos um item ao pedido.");
        recusa(c -> c.put("itens", java.util.Arrays.asList((Object) null)), "[itens] Item do cardápio inválido.");
        recusa(c -> c.put("itens", List.of(item(null, 1))), "[itens] Item do cardápio inválido.");
        recusa(c -> c.put("itens", List.of(item(marmitaGrande, null))),
                "[itens] A quantidade de cada item deve ser um número inteiro de 1 a 999.");
        recusa(c -> c.put("itens", List.of(item(marmitaGrande, 1), item(marmitaGrande, 2))),
                "[itens] O mesmo item aparece mais de uma vez no pedido.");
        recusa(c -> c.remove("total"), "[total] Informe o total do pedido.");
        recusa(c -> c.put("total", "100000.00"), "[total] O total do pedido deve ser de no máximo R$ 99.999,99.");
        recusa(c -> c.remove("canal"), "[canal] Escolha o canal de venda.");
        recusa(c -> c.put("canal", "BALCAO"), "[canal] Canal de venda inválido.");
        recusa(c -> c.remove("formaPagamento"), "[formaPagamento] Escolha a forma de pagamento.");
        recusa(c -> c.put("formaPagamento", "CHEQUE"), "[formaPagamento] Forma de pagamento inválida.");
        recusa(c -> c.remove("valorRecebido"), "[valorRecebido] Informe quanto o cliente entregou, em reais.");
        recusa(c -> c.put("formaPagamento", "PIX"),
                "[valorRecebido] O valor recebido só vale para pagamento em dinheiro.");
        recusa(c -> c.put("valorRecebido", "abc"), "[valorRecebido] Informe um valor recebido válido, em reais.");
        recusa(c -> c.put("valorRecebido", "100.555"), "[valorRecebido] Use no máximo duas casas decimais.");
        recusa(c -> c.put("valorRecebido", "100000.00"),
                "[valorRecebido] O valor recebido deve ser de no máximo R$ 99.999,99.");
        recusa(c -> c.put("valorRecebido", "63.99"), "[valorRecebido] O valor recebido é menor que o total do pedido.");
        recusa(c -> c.put("observacao", "o".repeat(101)),
                "[observacao] A observação deve ter no máximo 100 caracteres.");
        assertEquals(0L, contar("pedido"));
        assertEquals(0L, contar("item_pedido"));
        assertEquals(0L, contar("lancamento"));
    }

    @Test
    void identificadoresInvalidos() {
        preparar();
        for (Object id : new Object[] {"abc", -1, "+3", true, "99999999999999999999", 2.5}) {
            recusa(c -> c.put("itens", List.of(item(id, 1))), "[itens] Item do cardápio inválido.");
        }
    }

    @Test
    void quantidadesInvalidas() {
        preparar();
        for (Object quantidade : new Object[] {0, 1000, 2.5, "x", -1, true}) {
            recusa(c -> c.put("itens", List.of(item(marmitaGrande, quantidade))),
                    "[itens] A quantidade de cada item deve ser um número inteiro de 1 a 999.");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "10.555", "1e3", "-5.00", "+5"})
    void totaisInvalidos(String total) {
        preparar();
        recusa(c -> c.put("total", total), "[total] Informe o total do pedido.");
    }

    @Test
    void corpoComDoisProblemasRecebeSoOPrimeiro() {
        preparar();
        recusa(c -> {
            c.put("cliente", "");
            c.put("canal", "BALCAO");
        }, "[cliente] Informe o nome do cliente.");
        recusa(c -> {
            c.put("total", "0");
            c.put("observacao", "o".repeat(101));
        }, "[total] Informe o total do pedido.");
    }

    @Test
    void corpoAusenteRecusaOCliente() {
        preparar();
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<Map> resposta = restTemplate.postForEntity(url(pedidos(dia)),
                new HttpEntity<>(null, cabecalhos), Map.class);
        assertRecusaCampo(resposta, "[cliente] Informe o nome do cliente.");
        assertRecusaCampo(registrarComErro(dia, Map.of()), "[cliente] Informe o nome do cliente.");
        assertEquals(antes, fotografia());
    }

    @Test
    void corpoInvalidoComDiaInexistenteResponde400() {
        preparar();
        Map<String, Object> corpo = pedidoDoContrato();
        corpo.put("cliente", "");

        assertRecusaCampo(registrarComErro(dia + 999, corpo), "[cliente] Informe o nome do cliente.");
        assertRecusaCampo(registrarComErro("abc", corpo), "[cliente] Informe o nome do cliente.");
        assertEquals(antes, fotografia());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "+17", "-1", "99999999999999999999", "999999"})
    void diaInvalidoOuInexistenteComCorpoValidoResponde404(String diaId) {
        preparar();
        String caminho = "+17".equals(diaId) ? "+" + dia : diaId;

        ResponseEntity<Map> resposta = registrarComErro(caminho, pedidoDoContrato());

        assertRecusaNegocio(resposta, 404, DiaMensagens.DIA_NAO_ENCONTRADO);
        assertEquals(antes, fotografia());
    }

    @Test
    void outrosMetodosNaRotaRespondemErroSemGravar() {
        preparar();
        ResponseEntity<Map> lista = chamar(HttpMethod.GET, dia, pedidoDoContrato());
        assertEquals(200, lista.getStatusCode().value(), "GET lista os pedidos do dia");
        assertEquals(List.of(), lista.getBody().get("itens"));
        for (HttpMethod metodo : List.of(HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE)) {
            ResponseEntity<Map> resposta = chamar(metodo, dia, pedidoDoContrato());
            assertFalse(resposta.getStatusCode().is2xxSuccessful(), metodo.name());
            assertEquals(405, resposta.getStatusCode().value(), metodo.name());
        }
        assertEquals(antes, fotografia());
    }

    @Test
    void asMensagensReaproveitadasSaoAsDoLancamento() {
        preparar();
        recusa(c -> c.remove("canal"), "[canal] " + MensagensLancamento.CANAL_OBRIGATORIO);
    }
}
