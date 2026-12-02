package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;

/**
 * Totais do dia com saídas: a sangria tem total próprio, não é despesa e não entra
 * no resultado (Art. VIII). Vale para o dia atual e para o histórico.
 */
class DiaTotaisSaidaIT extends DiaIntegrationTestBase {

    @Test
    void oDiaAtualSeparaDespesasESangrias() {
        DiaDTO dia = criarDiaAtual();
        lancar(dia.getId(), "VENDA", "200.00");
        lancarSaida(dia.getId(), "30.00", "PAGAMENTO_MOTOBOY", "GAVETA");
        lancarSaida(dia.getId(), "20.00", "COMPRA_INSUMOS", "CONTA_PIX");
        lancarSaida(dia.getId(), "50.00", "SANGRIA", "GAVETA");

        DiaDTO atual = criarDiaAtual();

        assertEquals(4L, atual.getTotalLancamentos());
        assertEquals("200.00", atual.getTotalEntradas());
        assertEquals("50.00", atual.getTotalDespesas());
        assertEquals("50.00", atual.getTotalSangrias());
        assertEquals("150.00", atual.getResultado());
    }

    @Test
    void oHistoricoSeparaDespesasESangrias() {
        DiaDTO dia = criarDiaAtual();
        lancar(dia.getId(), "VENDA", "100.00");
        lancarSaida(dia.getId(), "10.00", "OUTRAS_DESPESAS", "GAVETA");
        lancarSaida(dia.getId(), "40.00", "SANGRIA", "GAVETA");
        encerrar(dia.getId().toString());

        var historico = historico().getBody();

        assertNotNull(historico);
        DiaDTO encerrado = historico.itens().get(0);
        assertEquals("10.00", encerrado.getTotalDespesas());
        assertEquals("40.00", encerrado.getTotalSangrias());
        assertEquals("90.00", encerrado.getResultado());
    }
}
