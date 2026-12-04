package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.com.beneditofogao.business.dia.DiaDTO;
import br.com.beneditofogao.business.dia.EncerramentoDiaDTO;
import br.com.beneditofogao.business.dia.FechamentoTesteApoio;
import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Apoio dos testes de ponta a ponta do registro de pedido, com PostgreSQL real e a sessão
 * de teste. Cada teste começa e termina com as tabelas do pedido, do caixa e do cardápio
 * vazias, na ordem das referências.
 */
abstract class PedidoIntegrationTestBase extends AbstractIntegrationTest {

    protected static final String ATUAL = "/api/v1/dias/atual";

    protected Long marmitaGrande;
    protected Long marmitaPequena;
    protected Long sucoNatural;
    protected Long refrigeranteLata;
    protected Long pratoAntigo;

    @BeforeEach
    void prepararCardapio() {
        limparTabelas();
        marmitaGrande = inserirItem("Marmita grande", "28.00", true);
        marmitaPequena = inserirItem("Marmita pequena", "20.00", true);
        sucoNatural = inserirItem("Suco natural", "8.00", true);
        refrigeranteLata = inserirItem("Refrigerante lata", "6.00", true);
        pratoAntigo = inserirItem("Prato antigo", "18.00", false);
    }

    @AfterEach
    void limparDepoisDoTeste() {
        limparTabelas();
    }

    protected void limparTabelas() {
        jdbc.execute("DELETE FROM item_pedido");
        jdbc.execute("DELETE FROM pedido");
        jdbc.execute("DELETE FROM lancamento");
        jdbc.execute("DELETE FROM dia");
        jdbc.execute("DELETE FROM item_cardapio");
    }

    protected Long inserirItem(String nome, String preco, boolean ativo) {
        return jdbc.queryForObject("""
                INSERT INTO item_cardapio (nome, preco, data_hora_criacao, ativo)
                VALUES (?, CAST(? AS NUMERIC), now(), ?)
                RETURNING id
                """, Long.class, nome, preco, ativo);
    }

    protected Long diaAtual() {
        return restTemplate.getForEntity(url(ATUAL), DiaDTO.class).getBody().getId();
    }

    protected ResponseEntity<EncerramentoDiaDTO> encerrar(Long diaId) {
        return FechamentoTesteApoio.encerrar(restTemplate, this::url, diaId.toString(), EncerramentoDiaDTO.class);
    }

    protected static String pedidos(Object diaId) {
        return "/api/v1/dias/" + diaId + "/pedidos";
    }

    /** Item do corpo; os valores vão como vieram, número ou texto. */
    protected static Map<String, Object> item(Object itemCardapioId, Object quantidade) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("itemCardapioId", itemCardapioId);
        item.put("quantidade", quantidade);
        return item;
    }

    /** Pedido em PIX, sem telefone e sem observação. */
    protected static Map<String, Object> pedidoPix(String cliente, String total, Map<?, ?>... itens) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("cliente", cliente);
        corpo.put("canal", "IFOOD");
        corpo.put("formaPagamento", "PIX");
        corpo.put("total", total);
        corpo.put("itens", new ArrayList<>(List.of(itens)));
        return corpo;
    }

    /** Pedido em dinheiro com o valor recebido. */
    protected static Map<String, Object> pedidoDinheiro(String cliente, String total, String recebido,
                                                        Map<?, ?>... itens) {
        Map<String, Object> corpo = pedidoPix(cliente, total, itens);
        corpo.put("canal", "WHATSAPP_BALCAO");
        corpo.put("formaPagamento", "DINHEIRO");
        corpo.put("valorRecebido", recebido);
        return corpo;
    }

    /** O pedido do exemplo do contrato: 2 marmitas grandes e 1 suco, em dinheiro, recebendo 100. */
    protected Map<String, Object> pedidoDoContrato() {
        Map<String, Object> corpo = pedidoDinheiro("Maria", "64.00", "100.00",
                item(marmitaGrande, 2), item(sucoNatural, 1));
        corpo.put("telefone", "91988887777");
        corpo.put("observacao", "sem pimenta");
        return corpo;
    }

    protected ResponseEntity<PedidoDTO> registrar(Object diaId, Object corpo) {
        return restTemplate.postForEntity(url(pedidos(diaId)), json(corpo), PedidoDTO.class);
    }

    protected ResponseEntity<Map> registrarComErro(Object diaId, Object corpo) {
        return restTemplate.postForEntity(url(pedidos(diaId)), json(corpo), Map.class);
    }

    protected ResponseEntity<Map> chamar(HttpMethod metodo, Object diaId, Object corpo) {
        return restTemplate.exchange(url(pedidos(diaId)), metodo, json(corpo), Map.class);
    }

    protected ResponseEntity<Map> listar(Object diaId) {
        return restTemplate.getForEntity(url(pedidos(diaId)), Map.class);
    }

    protected static String cancelamento(Object diaId, Object pedidoId) {
        return pedidos(diaId) + "/" + pedidoId + "/cancelamento";
    }

    protected ResponseEntity<Map> cancelar(Object diaId, Object pedidoId) {
        return restTemplate.postForEntity(url(cancelamento(diaId, pedidoId)), null, Map.class);
    }

    protected ResponseEntity<Map> estornarVenda(Object diaId, Object lancamentoId) {
        return restTemplate.postForEntity(
                url("/api/v1/dias/" + diaId + "/lancamentos/" + lancamentoId + "/estorno"), null, Map.class);
    }

    protected OffsetDateTime estornadoEm(Long lancamentoId) {
        return jdbc.queryForObject("SELECT estornado_em FROM lancamento WHERE id = ?", OffsetDateTime.class,
                lancamentoId);
    }

    /** Relação de itens vendidos do dia; o identificador vai codificado, para aceitar espaço e outros alfabetos. */
    protected ResponseEntity<Map> itensVendidos(Object diaId) {
        String codificado = URLEncoder.encode(String.valueOf(diaId), StandardCharsets.UTF_8).replace("+", "%20");
        return restTemplate.getForEntity(URI.create(url("/api/v1/dias/" + codificado + "/itens-vendidos")),
                Map.class);
    }

    /** Uma linha esperada da relação, no formato da resposta. */
    protected static Map<String, Object> linha(String nome, int quantidade, String valor) {
        Map<String, Object> linha = new LinkedHashMap<>();
        linha.put("nome", nome);
        linha.put("quantidade", quantidade);
        linha.put("valor", valor);
        return linha;
    }

    /** Confere o corpo inteiro da relação: o dia, as linhas na ordem e o total. */
    protected void assertRelacao(Long diaId, ResponseEntity<Map> resposta, int quantidadeTotal, String valorTotal,
                                 List<Map<String, Object>> linhas) {
        assertEquals(200, resposta.getStatusCode().value(), String.valueOf(resposta.getBody()));
        assertEquals(diaId, ((Number) resposta.getBody().get("diaId")).longValue());
        assertEquals(linhas, resposta.getBody().get("itens"));
        assertEquals(Map.of("quantidade", quantidadeTotal, "valor", valorTotal), resposta.getBody().get("total"));
    }

    /** Venda lançada direto na aba de vendas, sem pedido. */
    protected ResponseEntity<Map> vendaSemPedido(Long diaId, String valor) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("tipo", "VENDA");
        corpo.put("valor", valor);
        corpo.put("canal", "WHATSAPP_BALCAO");
        corpo.put("formaPagamento", "PIX");
        return restTemplate.postForEntity(url("/api/v1/dias/" + diaId + "/lancamentos"), json(corpo), Map.class);
    }

    @SuppressWarnings("unchecked")
    protected static List<Map<String, Object>> itensDaLista(ResponseEntity<Map> lista) {
        return (List<Map<String, Object>>) lista.getBody().get("itens");
    }

    protected static HttpEntity<Object> json(Object corpo) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(corpo, cabecalhos);
    }

    protected long contar(String tabela) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela, Long.class);
    }

    /** Fotografia das tabelas que um registro grava, para provar que uma recusa não mudou nada. */
    protected List<Map<String, Object>> fotografia() {
        List<Map<String, Object>> linhas = new ArrayList<>();
        linhas.addAll(jdbc.queryForList("SELECT * FROM pedido ORDER BY id"));
        linhas.addAll(jdbc.queryForList("SELECT * FROM item_pedido ORDER BY id"));
        linhas.addAll(jdbc.queryForList("SELECT * FROM lancamento ORDER BY id"));
        linhas.addAll(jdbc.queryForList("SELECT * FROM dia ORDER BY id"));
        return linhas;
    }

    protected Map<String, Object> venda(Long lancamentoId) {
        return jdbc.queryForMap("""
                SELECT tipo, valor::text AS valor, canal, forma_pagamento, valor_recebido::text AS valor_recebido,
                       troco::text AS troco, descricao, origem, categoria, origem_recurso,
                       registrado_em, dia_id
                  FROM lancamento WHERE id = ?
                """, lancamentoId);
    }

    protected static void assertRecusaCampo(ResponseEntity<Map> resposta, String esperado) {
        assertEquals(400, resposta.getStatusCode().value(), String.valueOf(resposta.getBody()));
        assertEquals(esperado, resposta.getBody().get("message"));
    }

    protected static void assertRecusaNegocio(ResponseEntity<Map> resposta, int status, String mensagem) {
        assertEquals(status, resposta.getStatusCode().value(), String.valueOf(resposta.getBody()));
        assertEquals(mensagem, resposta.getBody().get("mensagem"));
        assertEquals(Boolean.FALSE, resposta.getBody().get("sucesso"));
        assertEquals(List.of(mensagem), resposta.getBody().get("erros"));
    }
}
