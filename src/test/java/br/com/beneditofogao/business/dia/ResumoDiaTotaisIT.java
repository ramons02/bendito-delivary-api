package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/**
 * Fórmulas do Artigo VIII conferidas pelo resumo, com os lançamentos registrados
 * pelas rotas das HU-003, HU-004 e HU-005.
 */
class ResumoDiaTotaisIT extends DiaIntegrationTestBase {

    private ResumoDiaDTO resumoDe(Long diaId) {
        ResumoDiaDTO resumo = resumo(diaId).getBody();
        assertNotNull(resumo);
        return resumo;
    }

    private void criado(org.springframework.http.ResponseEntity<?> resposta) {
        assertEquals(HttpStatus.CREATED, resposta.getStatusCode(), String.valueOf(resposta.getBody()));
    }

    @Test
    void oDiaDoExemploDoModeloDeDados() {
        Long dia = criarDiaAtual().getId();
        criado(registrarVenda(dia, "100.00", "DINHEIRO"));
        criado(registrarVenda(dia, "50.00", "PIX"));
        criado(registrarVenda(dia, "30.00", "CARTAO_CREDITO"));
        criado(registrarVenda(dia, "20.00", "CARTAO_DEBITO"));
        criado(registrarVenda(dia, "10.00", "VOUCHER_VR"));
        criado(registrarVenda(dia, "40.00", "PAGO_ONLINE_APP"));
        criado(registrarSaida(dia, "30.00", "PAGAMENTO_MOTOBOY", "GAVETA"));
        criado(registrarSaida(dia, "20.00", "COMPRA_INSUMOS", "CONTA_PIX"));
        criado(registrarSaida(dia, "15.00", "SANGRIA", null));

        ResumoDiaDTO resumo = resumoDe(dia);

        assertEquals("100.00", resumo.vendasEmDinheiro());
        assertEquals("45.00", resumo.saidasDaGaveta());
        assertEquals("55.00", resumo.dinheiroEmGaveta());
        assertEquals("150.00", resumo.recebimentosDigitais());
        assertEquals("250.00", resumo.totalEntradas());
        assertEquals("50.00", resumo.despesas());
        assertEquals("15.00", resumo.sangrias());
        assertEquals("200.00", resumo.resultado());
        assertFalse(resumo.dinheiroEmGavetaNegativo());
        assertFalse(resumo.resultadoNegativo());
    }

    @Test
    void aSangriaReduzAGavetaSemEntrarNasDespesasNemNoResultado() {
        Long dia = criarDiaAtual().getId();
        criado(registrarVenda(dia, "100.00", "DINHEIRO"));
        ResumoDiaDTO antes = resumoDe(dia);

        criado(registrarSaida(dia, "40.00", "SANGRIA", "GAVETA"));
        ResumoDiaDTO depois = resumoDe(dia);

        assertEquals("100.00", antes.dinheiroEmGaveta());
        assertEquals("60.00", depois.dinheiroEmGaveta());
        assertEquals("40.00", depois.sangrias());
        assertEquals(antes.despesas(), depois.despesas());
        assertEquals(antes.resultado(), depois.resultado());
    }

    @Test
    void aSaidaPorContaPixNaoMexeNaGaveta() {
        Long dia = criarDiaAtual().getId();
        criado(registrarVenda(dia, "100.00", "DINHEIRO"));
        criado(registrarSaida(dia, "25.00", "OUTRAS_DESPESAS", "CONTA_PIX"));

        ResumoDiaDTO resumo = resumoDe(dia);

        assertEquals("0.00", resumo.saidasDaGaveta());
        assertEquals("100.00", resumo.dinheiroEmGaveta());
        assertEquals("25.00", resumo.despesas());
        assertEquals("75.00", resumo.resultado());
    }

    @Test
    void aVendaEmDinheiroComTrocoSomaSoOValorDaVenda() {
        Long dia = criarDiaAtual().getId();
        criado(registrarVenda(dia, "32.50", "DINHEIRO", "50.00"));

        ResumoDiaDTO resumo = resumoDe(dia);

        assertEquals("32.50", resumo.vendasEmDinheiro());
        assertEquals("32.50", resumo.dinheiroEmGaveta());
        assertEquals("32.50", resumo.totalEntradas());
        assertEquals("32.50", resumo.resultado());
    }

    @Test
    void dinheiroEmGavetaNegativoPorSaidaMaiorQueAsVendas() {
        Long dia = criarDiaAtual().getId();
        criado(registrarVenda(dia, "20.00", "DINHEIRO"));
        criado(registrarVenda(dia, "100.00", "PIX"));
        criado(registrarSaida(dia, "50.00", "COMPRA_EMERGENCIAL", "GAVETA"));

        ResumoDiaDTO resumo = resumoDe(dia);

        assertEquals("-30.00", resumo.dinheiroEmGaveta());
        assertTrue(resumo.dinheiroEmGavetaNegativo());
        assertEquals("70.00", resumo.resultado());
        assertFalse(resumo.resultadoNegativo());
    }

    @Test
    void resultadoNegativo() {
        Long dia = criarDiaAtual().getId();
        criado(registrarVenda(dia, "10.00", "PIX"));
        criado(registrarSaida(dia, "35.00", "COMPRA_INSUMOS", "CONTA_PIX"));

        ResumoDiaDTO resumo = resumoDe(dia);

        assertEquals("-25.00", resumo.resultado());
        assertTrue(resumo.resultadoNegativo());
        assertEquals("0.00", resumo.dinheiroEmGaveta());
        assertFalse(resumo.dinheiroEmGavetaNegativo());
    }
}
