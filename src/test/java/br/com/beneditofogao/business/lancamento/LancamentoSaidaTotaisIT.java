package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/**
 * Totais pela leitura direta dos lançamentos do dia, como pede o Artigo VIII. O
 * painel da HU-006 passa a mostrar estes mesmos números.
 */
class LancamentoSaidaTotaisIT extends LancamentoIntegrationTestBase {

    @Test
    void despesasESangriasSaoDisjuntasEODinheiroEmGavetaSoPerdeASaidaDaGaveta() {
        DiaDTO dia = criarDiaAtual();
        Map<String, Object> vendaDinheiro = vendaValida();
        vendaDinheiro.put("valor", "200.00");
        vendaDinheiro.put("valorRecebido", "200.00");
        registrar(dia.getId(), vendaDinheiro);
        registrar(dia.getId(), venda("VENDA", "50.00", "IFOOD", "PIX", null));

        registrar(dia.getId(), saida("30.00", "PAGAMENTO_MOTOBOY", "GAVETA", null));
        registrar(dia.getId(), saida("20.00", "COMPRA_INSUMOS", "CONTA_PIX", null));
        registrar(dia.getId(), saida("15.00", "COMPRA_EMERGENCIAL", "GAVETA", null));
        registrar(dia.getId(), saida("5.00", "OUTRAS_DESPESAS", "CONTA_PIX", null));
        registrar(dia.getId(), saida("40.00", "SANGRIA", null, null));

        assertEquals(new BigDecimal("70.00"), soma(dia.getId(), "tipo = 'SAIDA' AND categoria <> 'SANGRIA'"));
        assertEquals(new BigDecimal("40.00"), soma(dia.getId(), "tipo = 'SAIDA' AND categoria = 'SANGRIA'"));
        assertEquals(new BigDecimal("110.00"), soma(dia.getId(), "tipo = 'SAIDA'"));

        // Dinheiro em gaveta: vendas em dinheiro menos as saídas da gaveta, sangria inclusive.
        assertEquals(new BigDecimal("115.00"), dinheiroEmGaveta(dia.getId()));

        DiaDTO atual = criarDiaAtual();
        assertEquals("250.00", atual.getTotalEntradas());
        assertEquals("70.00", atual.getTotalDespesas());
        assertEquals("40.00", atual.getTotalSangrias());
        assertEquals("180.00", atual.getResultado());
    }

    @Test
    void saidaDaGavetaMaiorQueODinheiroEmGavetaEAceitaEDeixaOSaldoNegativo() {
        DiaDTO dia = criarDiaAtual();
        Map<String, Object> vendaDinheiro = vendaValida();
        vendaDinheiro.put("valor", "10.00");
        vendaDinheiro.put("valorRecebido", "10.00");
        registrar(dia.getId(), vendaDinheiro);

        var resposta = registrar(dia.getId(), saida("50.00", "COMPRA_EMERGENCIAL", "GAVETA", null));

        assertEquals(HttpStatus.CREATED, resposta.getStatusCode());
        assertEquals(new BigDecimal("-40.00"), dinheiroEmGaveta(dia.getId()));
    }

    @Test
    void aSaidaPorContaPixNaoMexeNoDinheiroEmGaveta() {
        DiaDTO dia = criarDiaAtual();
        Map<String, Object> vendaDinheiro = vendaValida();
        vendaDinheiro.put("valor", "80.00");
        vendaDinheiro.put("valorRecebido", "100.00");
        registrar(dia.getId(), vendaDinheiro);

        registrar(dia.getId(), saida("30.00", "COMPRA_INSUMOS", "CONTA_PIX", null));

        assertEquals(new BigDecimal("80.00"), dinheiroEmGaveta(dia.getId()));
    }

    private BigDecimal soma(Long diaId, String filtro) {
        return jdbc.queryForObject(
                "SELECT COALESCE(SUM(valor), 0) FROM lancamento WHERE dia_id = ? AND " + filtro,
                BigDecimal.class, diaId);
    }

    private BigDecimal dinheiroEmGaveta(Long diaId) {
        return jdbc.queryForObject("""
                SELECT COALESCE(SUM(valor) FILTER (WHERE tipo = 'VENDA' AND forma_pagamento = 'DINHEIRO'), 0)
                     - COALESCE(SUM(valor) FILTER (WHERE tipo = 'SAIDA' AND origem_recurso = 'GAVETA'), 0)
                  FROM lancamento WHERE dia_id = ?
                """, BigDecimal.class, diaId);
    }
}
