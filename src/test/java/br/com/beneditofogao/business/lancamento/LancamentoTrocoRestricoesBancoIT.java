package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class LancamentoTrocoRestricoesBancoIT extends LancamentoIntegrationTestBase {

    @Test
    void oBancoAceitaDinheiroComRecebidoETrocoCoerentes() {
        DiaDTO dia = criarDiaAtual();
        assertDoesNotThrow(() -> inserir(dia.getId(), "32.50", "DINHEIRO", "50.00", "17.50"));
    }

    @Test
    void oBancoRecusaDinheiroSemRecebidoOuSemTroco() {
        DiaDTO dia = criarDiaAtual();
        assertThrows(DataIntegrityViolationException.class,
                () -> inserir(dia.getId(), "32.50", "DINHEIRO", null, null));
        assertThrows(DataIntegrityViolationException.class,
                () -> inserir(dia.getId(), "32.50", "DINHEIRO", "50.00", null));
    }

    @Test
    void oBancoRecusaRecebidoMenorQueOValor() {
        DiaDTO dia = criarDiaAtual();
        assertThrows(DataIntegrityViolationException.class,
                () -> inserir(dia.getId(), "32.50", "DINHEIRO", "30.00", "-2.50"));
    }

    @Test
    void oBancoRecusaTrocoDiferenteDaDiferenca() {
        DiaDTO dia = criarDiaAtual();
        assertThrows(DataIntegrityViolationException.class,
                () -> inserir(dia.getId(), "32.50", "DINHEIRO", "50.00", "20.00"));
    }

    @Test
    void oBancoRecusaRecebidoOuTrocoForaDeDinheiro() {
        DiaDTO dia = criarDiaAtual();
        assertThrows(DataIntegrityViolationException.class,
                () -> inserir(dia.getId(), "32.50", "PIX", "50.00", null));
        assertThrows(DataIntegrityViolationException.class,
                () -> inserir(dia.getId(), "32.50", "PIX", null, "0.00"));
    }

    @Test
    void oBancoRecusaRecebidoAcimaDoLimite() {
        DiaDTO dia = criarDiaAtual();
        assertThrows(DataIntegrityViolationException.class,
                () -> inserir(dia.getId(), "32.50", "DINHEIRO", "100000.00", "99967.50"));
    }

    private void inserir(Long diaId, String valor, String forma, String recebido, String troco) {
        jdbc.update("""
                INSERT INTO lancamento
                    (dia_id, tipo, valor, canal, forma_pagamento, origem, registrado_em,
                     data_hora_criacao, valor_recebido, troco, ativo)
                VALUES (?, 'VENDA', ?, 'WHATSAPP_BALCAO', ?, 'MANUAL', now(), now(), ?, ?, true)
                """, diaId, new BigDecimal(valor), forma,
                recebido == null ? null : new BigDecimal(recebido),
                troco == null ? null : new BigDecimal(troco));
    }
}
