package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/**
 * O estorno tira a movimentação de todos os totais do resumo, e o resumo antes e
 * depois difere exatamente pelo valor estornado. O dia encerrado não muda.
 */
class ResumoDiaEstornoIT extends DiaIntegrationTestBase {

    private static BigDecimal v(String valor) {
        return new BigDecimal(valor);
    }

    @Test
    void oEstornoDeUmaVendaEmDinheiroTiraOValorDosTotais() {
        DiaDTO dia = criarDiaAtual();
        registrarVenda(dia.getId(), "32.50", "DINHEIRO");
        Long venda = idDe(registrarVenda(dia.getId(), "20.00", "DINHEIRO"));
        registrarSaida(dia.getId(), "10.00", "PAGAMENTO_MOTOBOY", "GAVETA");
        ResumoDiaDTO antes = resumo(dia.getId()).getBody();

        assertEquals(200, estornar(dia.getId(), venda).getStatusCode().value());
        ResumoDiaDTO depois = resumo(dia.getId()).getBody();

        assertEquals(v(antes.vendasEmDinheiro()).subtract(v("20.00")), v(depois.vendasEmDinheiro()));
        assertEquals(v(antes.dinheiroEmGaveta()).subtract(v("20.00")), v(depois.dinheiroEmGaveta()));
        assertEquals(v(antes.totalEntradas()).subtract(v("20.00")), v(depois.totalEntradas()));
        assertEquals(v(antes.resultado()).subtract(v("20.00")), v(depois.resultado()));
        assertEquals(antes.despesas(), depois.despesas());
        assertEquals(antes.saidasDaGaveta(), depois.saidasDaGaveta());
        assertEquals("32.50", depois.totalEntradas());
        assertEquals("22.50", depois.dinheiroEmGaveta());
    }

    @Test
    void oEstornoDeUmaVendaDigitalTiraOValorDaFormaEDosRecebimentosDigitais() {
        DiaDTO dia = criarDiaAtual();
        registrarVenda(dia.getId(), "50.00", "PIX");
        Long venda = idDe(registrarVenda(dia.getId(), "40.00", "PIX"));

        estornar(dia.getId(), venda);
        ResumoDiaDTO depois = resumo(dia.getId()).getBody();

        assertEquals("50.00", depois.recebimentosDigitais());
        assertEquals("50.00", depois.porFormaPagamento().get(0).total());
        assertEquals("50.00", depois.totalEntradas());
    }

    @Test
    void oEstornoDeUmaSaidaDaGavetaTiraOValorDasDespesasEDaGaveta() {
        DiaDTO dia = criarDiaAtual();
        registrarVenda(dia.getId(), "100.00", "DINHEIRO");
        Long saida = idDe(registrarSaida(dia.getId(), "30.00", "PAGAMENTO_MOTOBOY", "GAVETA"));
        Long sangria = idDe(registrarSaida(dia.getId(), "15.00", "SANGRIA", null));
        ResumoDiaDTO antes = resumo(dia.getId()).getBody();

        estornar(dia.getId(), saida);
        ResumoDiaDTO semSaida = resumo(dia.getId()).getBody();

        assertEquals(v(antes.despesas()).subtract(v("30.00")), v(semSaida.despesas()));
        assertEquals(v(antes.saidasDaGaveta()).subtract(v("30.00")), v(semSaida.saidasDaGaveta()));
        assertEquals(v(antes.dinheiroEmGaveta()).add(v("30.00")), v(semSaida.dinheiroEmGaveta()));
        assertEquals(v(antes.resultado()).add(v("30.00")), v(semSaida.resultado()));
        assertEquals(antes.sangrias(), semSaida.sangrias());

        estornar(dia.getId(), sangria);
        ResumoDiaDTO semSangria = resumo(dia.getId()).getBody();

        assertEquals("0.00", semSangria.sangrias());
        assertEquals("0.00", semSangria.saidasDaGaveta());
        assertEquals("100.00", semSangria.dinheiroEmGaveta());
        assertEquals(semSaida.resultado(), semSangria.resultado());
    }

    @Test
    void oDiaEncerradoNaoEAfetadoPelaTentativaDeEstorno() {
        DiaDTO dia = criarDiaAtual();
        Long venda = idDe(registrarVenda(dia.getId(), "40.00", "PIX"));
        registrarSaida(dia.getId(), "10.00", "PAGAMENTO_MOTOBOY", "GAVETA");
        encerrar(dia.getId().toString());
        ResumoDiaDTO antes = resumo(dia.getId()).getBody();

        assertEquals(422, estornar(dia.getId(), venda).getStatusCode().value());

        assertEquals(antes, resumo(dia.getId()).getBody());
    }
}
