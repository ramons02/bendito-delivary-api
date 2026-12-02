package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class LancamentoSaidaRestricoesBancoIT extends LancamentoIntegrationTestBase {

    @Test
    void oBancoAceitaASaidaCoerente() {
        DiaDTO dia = criarDiaAtual();
        assertDoesNotThrow(() -> saida(dia.getId(), "10.00", "COMPRA_INSUMOS", "GAVETA", null, null, null, null));
        assertDoesNotThrow(() -> saida(dia.getId(), "10.00", "SANGRIA", "GAVETA", null, null, null, null));
    }

    @Test
    void oBancoRecusaSaidaSemCategoriaOuSemOrigem() {
        DiaDTO dia = criarDiaAtual();
        recusa(() -> saida(dia.getId(), "10.00", null, "GAVETA", null, null, null, null));
        recusa(() -> saida(dia.getId(), "10.00", "COMPRA_INSUMOS", null, null, null, null, null));
    }

    @Test
    void oBancoRecusaCategoriaOuOrigemForaDaLista() {
        DiaDTO dia = criarDiaAtual();
        recusa(() -> saida(dia.getId(), "10.00", "ALUGUEL", "GAVETA", null, null, null, null));
        recusa(() -> saida(dia.getId(), "10.00", "COMPRA_INSUMOS", "COFRE", null, null, null, null));
    }

    @Test
    void oBancoRecusaSaidaComCamposDaVenda() {
        DiaDTO dia = criarDiaAtual();
        recusa(() -> saida(dia.getId(), "10.00", "COMPRA_INSUMOS", "GAVETA", "IFOOD", null, null, null));
        recusa(() -> saida(dia.getId(), "10.00", "COMPRA_INSUMOS", "GAVETA", null, "PIX", null, null));
        recusa(() -> saida(dia.getId(), "10.00", "COMPRA_INSUMOS", "GAVETA", null, null, "10.00", null));
        recusa(() -> saida(dia.getId(), "10.00", "COMPRA_INSUMOS", "GAVETA", null, null, null, "0.00"));
    }

    @Test
    void oBancoRecusaValorZeroOuAcimaDoLimite() {
        DiaDTO dia = criarDiaAtual();
        recusa(() -> saida(dia.getId(), "0.00", "COMPRA_INSUMOS", "GAVETA", null, null, null, null));
        recusa(() -> saida(dia.getId(), "100000.00", "COMPRA_INSUMOS", "GAVETA", null, null, null, null));
    }

    @Test
    void oBancoRecusaSangriaPorContaPix() {
        DiaDTO dia = criarDiaAtual();
        recusa(() -> saida(dia.getId(), "10.00", "SANGRIA", "CONTA_PIX", null, null, null, null));
    }

    @Test
    void oBancoRecusaVendaComCategoriaOuComOrigem() {
        DiaDTO dia = criarDiaAtual();
        recusa(() -> venda(dia.getId(), "SANGRIA", null));
        recusa(() -> venda(dia.getId(), null, "GAVETA"));
    }

    private void recusa(Runnable insercao) {
        assertThrows(DataIntegrityViolationException.class, insercao::run);
    }

    private void saida(Long diaId, String valor, String categoria, String origemRecurso, String canal,
                       String formaPagamento, String recebido, String troco) {
        jdbc.update("""
                INSERT INTO lancamento
                    (dia_id, tipo, valor, categoria, origem_recurso, canal, forma_pagamento,
                     valor_recebido, troco, origem, registrado_em, data_hora_criacao, ativo)
                VALUES (?, 'SAIDA', ?, ?, ?, ?, ?, ?, ?, 'MANUAL', now(), now(), true)
                """, diaId, new BigDecimal(valor), categoria, origemRecurso, canal, formaPagamento,
                recebido == null ? null : new BigDecimal(recebido),
                troco == null ? null : new BigDecimal(troco));
    }

    private void venda(Long diaId, String categoria, String origemRecurso) {
        jdbc.update("""
                INSERT INTO lancamento
                    (dia_id, tipo, valor, canal, forma_pagamento, categoria, origem_recurso,
                     origem, registrado_em, data_hora_criacao, ativo)
                VALUES (?, 'VENDA', 10.00, 'IFOOD', 'PIX', ?, ?, 'MANUAL', now(), now(), true)
                """, diaId, categoria, origemRecurso);
    }
}
