package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertThrows;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class LancamentoRestricoesBancoIT extends LancamentoIntegrationTestBase {

    @Test
    void oBancoRecusaVendaSemCanal() {
        DiaDTO dia = criarDiaAtual();
        assertThrows(DataIntegrityViolationException.class,
                () -> inserir(dia.getId(), "10.00", null, "DINHEIRO", null, "MANUAL"));
    }

    @Test
    void oBancoRecusaVendaSemFormaDePagamento() {
        DiaDTO dia = criarDiaAtual();
        assertThrows(DataIntegrityViolationException.class,
                () -> inserir(dia.getId(), "10.00", "WHATSAPP_BALCAO", null, null, "MANUAL"));
    }

    @Test
    void oBancoRecusaValorZeroOuNegativo() {
        DiaDTO dia = criarDiaAtual();
        assertThrows(DataIntegrityViolationException.class,
                () -> inserir(dia.getId(), "0.00", "WHATSAPP_BALCAO", "DINHEIRO", null, "MANUAL"));
        assertThrows(DataIntegrityViolationException.class,
                () -> inserir(dia.getId(), "-1.00", "WHATSAPP_BALCAO", "DINHEIRO", null, "MANUAL"));
    }

    @Test
    void oBancoRecusaValorAcimaDoLimite() {
        DiaDTO dia = criarDiaAtual();
        assertThrows(DataIntegrityViolationException.class,
                () -> inserir(dia.getId(), "100000.00", "WHATSAPP_BALCAO", "DINHEIRO", null, "MANUAL"));
    }

    @Test
    void oBancoRecusaCanalForaDaLista() {
        DiaDTO dia = criarDiaAtual();
        assertThrows(DataIntegrityViolationException.class,
                () -> inserir(dia.getId(), "10.00", "PIX", "DINHEIRO", null, "MANUAL"));
    }

    @Test
    void oBancoRecusaFormaDePagamentoForaDaLista() {
        DiaDTO dia = criarDiaAtual();
        assertThrows(DataIntegrityViolationException.class,
                () -> inserir(dia.getId(), "10.00", "WHATSAPP_BALCAO", "BOLETO", null, "MANUAL"));
    }

    @Test
    void oBancoRecusaDescricaoAcimaDeOitentaCaracteres() {
        DiaDTO dia = criarDiaAtual();
        assertThrows(DataIntegrityViolationException.class,
                () -> inserir(dia.getId(), "10.00", "WHATSAPP_BALCAO", "DINHEIRO",
                        "a".repeat(81), "MANUAL"));
    }

    @Test
    void oBancoRecusaOrigemForaDaLista() {
        DiaDTO dia = criarDiaAtual();
        assertThrows(DataIntegrityViolationException.class,
                () -> inserir(dia.getId(), "10.00", "WHATSAPP_BALCAO", "DINHEIRO", null, "OUTRA"));
    }

    private void inserir(Long diaId, String valor, String canal, String formaPagamento,
                         String descricao, String origem) {
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO lancamento
                        (dia_id, tipo, valor, canal, forma_pagamento, descricao, origem,
                         registrado_em, data_hora_criacao, ativo)
                    VALUES (?, 'VENDA', ?, ?, ?, ?, ?, now(), now(), true)
                    """);
            ps.setLong(1, diaId);
            ps.setBigDecimal(2, new BigDecimal(valor));
            texto(ps, 3, canal);
            texto(ps, 4, formaPagamento);
            texto(ps, 5, descricao);
            texto(ps, 6, origem);
            return ps;
        });
    }

    private void texto(PreparedStatement ps, int indice, String valor) throws SQLException {
        if (valor == null) {
            ps.setNull(indice, Types.VARCHAR);
        } else {
            ps.setString(indice, valor);
        }
    }
}
