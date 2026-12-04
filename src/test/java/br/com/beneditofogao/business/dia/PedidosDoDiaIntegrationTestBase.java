package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.com.beneditofogao.business.pedido.PedidoDTO;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Apoio das classes de ponta a ponta do detalhe e do CSV de um dia com pedidos: o
 * cardápio da massa, o registro do pedido pela rota real, o cancelamento pela lista de
 * pedidos e a limpeza das tabelas do pedido e do cardápio, na ordem das referências.
 */
abstract class PedidosDoDiaIntegrationTestBase extends ExportacaoIntegrationTestBase {

    protected Long marmitaGrande;
    protected Long marmitaPequena;
    protected Long sucoNatural;
    protected Long refrigeranteLata;

    @BeforeEach
    void prepararCardapio() {
        limparTabelas();
        marmitaGrande = inserirItem("Marmita grande", "28.00");
        marmitaPequena = inserirItem("Marmita pequena", "20.00");
        sucoNatural = inserirItem("Suco natural", "8.00");
        refrigeranteLata = inserirItem("Refrigerante lata", "6.00");
    }

    @Override
    protected void limparTabelas() {
        jdbc.execute("DELETE FROM item_pedido");
        jdbc.execute("DELETE FROM pedido");
        super.limparTabelas();
        jdbc.execute("DELETE FROM item_cardapio");
    }

    private Long inserirItem(String nome, String preco) {
        return jdbc.queryForObject("""
                INSERT INTO item_cardapio (nome, preco, data_hora_criacao, ativo)
                VALUES (?, CAST(? AS NUMERIC), now(), true)
                RETURNING id
                """, Long.class, nome, preco);
    }

    protected static Map<String, Object> item(Long itemCardapioId, int quantidade) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("itemCardapioId", itemCardapioId);
        item.put("quantidade", quantidade);
        return item;
    }

    /** Registra o pedido pela rota real e confere o 201; em dinheiro, recebe o valor exato. */
    protected PedidoDTO pedido(Long diaId, String cliente, String forma, String total, Object... itens) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("cliente", cliente);
        corpo.put("canal", "IFOOD");
        corpo.put("formaPagamento", forma);
        corpo.put("total", total);
        if ("DINHEIRO".equals(forma)) {
            corpo.put("valorRecebido", total);
        }
        corpo.put("itens", new ArrayList<>(List.of(itens)));
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<PedidoDTO> resposta = restTemplate.postForEntity(
                url("/api/v1/dias/" + diaId + "/pedidos"), new HttpEntity<>(corpo, cabecalhos), PedidoDTO.class);
        assertEquals(201, resposta.getStatusCode().value(), String.valueOf(resposta.getBody()));
        return resposta.getBody();
    }

    /** Cancela pela lista de pedidos, que estorna a venda ligada. */
    protected void cancelarPedido(Long diaId, Long pedidoId) {
        ResponseEntity<Map> resposta = restTemplate.postForEntity(
                url("/api/v1/dias/" + diaId + "/pedidos/" + pedidoId + "/cancelamento"), null, Map.class);
        assertEquals(200, resposta.getStatusCode().value(), String.valueOf(resposta.getBody()));
    }

    /** Encerra o dia pela conferência e pelo encerramento reais. */
    protected void encerrarDia(Long diaId) {
        assertEquals(200, encerrar(diaId.toString()).getStatusCode().value());
    }
}
