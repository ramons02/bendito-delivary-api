package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;

/**
 * Os totais de um dia encerrado são os mesmos no resumo e no histórico da HU-002,
 * porque as duas leituras usam as mesmas condições de soma.
 */
class ResumoDiaHistoricoCoerenciaIT extends DiaIntegrationTestBase {

    @Test
    void resumoEHistoricoConcordamNoDiaEncerrado() {
        Long dia = criarDiaAtual().getId();
        registrarVenda(dia, "100.00", "DINHEIRO", "150.00");
        registrarVenda(dia, "33.33", "PIX");
        registrarVenda(dia, "12.01", "PAGO_ONLINE_APP");
        registrarSaida(dia, "30.00", "PAGAMENTO_MOTOBOY", "GAVETA");
        registrarSaida(dia, "20.50", "COMPRA_INSUMOS", "CONTA_PIX");
        registrarSaida(dia, "15.00", "SANGRIA", "GAVETA");
        assertEquals(200, encerrar(dia.toString()).getStatusCode().value());

        ResumoDiaDTO resumo = resumo(dia).getBody();
        DiasEncerradosDTO historico = historico().getBody();

        assertNotNull(resumo);
        assertNotNull(historico);
        DiaDTO encerrado = historico.itens().stream()
                .filter(item -> item.getId().equals(dia)).findFirst().orElseThrow();
        assertEquals("ENCERRADO", resumo.estado());
        assertEquals(encerrado.getTotalEntradas(), resumo.totalEntradas());
        assertEquals(encerrado.getTotalDespesas(), resumo.despesas());
        assertEquals(encerrado.getTotalSangrias(), resumo.sangrias());
        assertEquals(encerrado.getResultado(), resumo.resultado());
        assertEquals("145.34", resumo.totalEntradas());
        assertEquals("50.50", resumo.despesas());
        assertEquals("15.00", resumo.sangrias());
        assertEquals("94.84", resumo.resultado());
    }

    @Test
    void diaEncerradoSemSaidasTambemConcorda() {
        Long dia = criarDiaAtual().getId();
        registrarVenda(dia, "7.00", "VOUCHER_VR");
        encerrar(dia.toString());

        ResumoDiaDTO resumo = resumo(dia).getBody();
        DiaDTO encerrado = historico().getBody().itens().get(0);

        assertEquals(encerrado.getTotalEntradas(), resumo.totalEntradas());
        assertEquals(encerrado.getTotalDespesas(), resumo.despesas());
        assertEquals(encerrado.getTotalSangrias(), resumo.sangrias());
        assertEquals(encerrado.getResultado(), resumo.resultado());
    }
}
