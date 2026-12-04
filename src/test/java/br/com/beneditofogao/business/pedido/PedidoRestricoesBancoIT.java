package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/** Restrições da V13, provadas inserindo direto no banco, sem passar pela validação. */
class PedidoRestricoesBancoIT extends PedidoIntegrationTestBase {

    private Long dia;
    private Long pedido;

    @BeforeEach
    void massa() {
        dia = jdbc.queryForObject("""
                INSERT INTO dia (data_inicio, hora_inicio, estado, data_hora_criacao, ativo)
                VALUES (CURRENT_DATE, '08:00', 'EM_ANDAMENTO', now(), true)
                RETURNING id
                """, Long.class);
        pedido = inserirPedido(1, novaVenda(), "Maria", null, null);
    }

    private Long novaVenda() {
        return jdbc.queryForObject("""
                INSERT INTO lancamento (dia_id, tipo, valor, canal, forma_pagamento, origem,
                                        registrado_em, data_hora_criacao, ativo)
                VALUES (?, 'VENDA', 28.00, 'IFOOD', 'PIX', 'PEDIDO', now(), now(), true)
                RETURNING id
                """, Long.class, dia);
    }

    private Long inserirPedido(int numero, Long lancamento, String cliente, String telefone, String observacao) {
        return jdbc.queryForObject("""
                INSERT INTO pedido (dia_id, numero, lancamento_id, cliente, telefone, observacao,
                                    registrado_em, data_hora_criacao, ativo)
                VALUES (?, ?, ?, ?, ?, ?, now(), now(), true)
                RETURNING id
                """, Long.class, dia, numero, lancamento, cliente, telefone, observacao);
    }

    private void inserirItem(Long pedidoId, int posicao, Long item, String preco, int quantidade) {
        jdbc.update("""
                INSERT INTO item_pedido (pedido_id, posicao, item_cardapio_id, nome, preco_unitario, quantidade)
                VALUES (?, ?, ?, 'Item', CAST(? AS NUMERIC), ?)
                """, pedidoId, posicao, item, preco, quantidade);
    }

    private void recusado(Runnable insercao) {
        assertThrows(DataIntegrityViolationException.class, insercao::run);
    }

    @Test
    void numeroRepetidoNoDiaERecusado() {
        recusado(() -> inserirPedido(1, novaVenda(), "Bia", null, null));
    }

    @Test
    void numeroZeroERecusado() {
        recusado(() -> inserirPedido(0, novaVenda(), "Bia", null, null));
    }

    @Test
    void vendaLigadaRepetidaERecusada() {
        Long venda = jdbc.queryForObject("SELECT lancamento_id FROM pedido WHERE id = ?", Long.class, pedido);
        recusado(() -> inserirPedido(2, venda, "Bia", null, null));
    }

    @Test
    void clienteVazioOuComEspacosNasPontasERecusado() {
        recusado(() -> inserirPedido(2, novaVenda(), "", null, null));
        recusado(() -> inserirPedido(3, novaVenda(), " Bia", null, null));
        recusado(() -> inserirPedido(4, novaVenda(), "Bia ", null, null));
    }

    @Test
    void telefoneForaDoFormatoERecusado() {
        recusado(() -> inserirPedido(2, novaVenda(), "Bia", "919888877", null));
        recusado(() -> inserirPedido(3, novaVenda(), "Bia", "(91)988887", null));
        assertDoesNotThrow(() -> inserirPedido(4, novaVenda(), "Bia", "9198888777", null));
        assertDoesNotThrow(() -> inserirPedido(5, novaVenda(), "Bia", "91988887777", null));
    }

    @Test
    void observacaoVaziaOuComEspacosNasPontasERecusada() {
        recusado(() -> inserirPedido(2, novaVenda(), "Bia", null, ""));
        recusado(() -> inserirPedido(3, novaVenda(), "Bia", null, " sem pimenta"));
        assertDoesNotThrow(() -> inserirPedido(4, novaVenda(), "Bia", null, "sem pimenta"));
    }

    @Test
    void quantidadeForaDaFaixaERecusada() {
        recusado(() -> inserirItem(pedido, 1, marmitaGrande, "28.00", 0));
        recusado(() -> inserirItem(pedido, 1, marmitaGrande, "28.00", 1000));
        assertDoesNotThrow(() -> inserirItem(pedido, 1, marmitaGrande, "28.00", 999));
    }

    @Test
    void precoZeroERecusado() {
        recusado(() -> inserirItem(pedido, 1, marmitaGrande, "0.00", 1));
    }

    @Test
    void itemRepetidoNoPedidoERecusado() {
        inserirItem(pedido, 1, marmitaGrande, "28.00", 1);
        recusado(() -> inserirItem(pedido, 2, marmitaGrande, "28.00", 1));
    }

    @Test
    void posicaoRepetidaNoPedidoERecusada() {
        inserirItem(pedido, 1, marmitaGrande, "28.00", 1);
        recusado(() -> inserirItem(pedido, 1, sucoNatural, "8.00", 1));
    }

    @Test
    void origemDeLancamentoForaDeManualEPedidoERecusadaEPedidoEAceito() {
        recusado(() -> jdbc.update("""
                INSERT INTO lancamento (dia_id, tipo, valor, canal, forma_pagamento, origem,
                                        registrado_em, data_hora_criacao, ativo)
                VALUES (?, 'VENDA', 10.00, 'IFOOD', 'PIX', 'OUTRA', now(), now(), true)
                """, dia));
        assertDoesNotThrow(this::novaVenda);
    }
}
