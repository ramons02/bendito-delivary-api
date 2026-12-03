package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.com.beneditofogao.business.dia.FechamentoCalculo.Situacao;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class FechamentoCalculoTest {

    private static BigDecimal v(String valor) {
        return new BigDecimal(valor);
    }

    @Test
    void esperadoEODinheiroEmGavetaMaisOTroco() {
        assertEquals(v("75.00"), FechamentoCalculo.esperado(v("55.00"), v("20.00")));
        assertEquals(v("55.00"), FechamentoCalculo.esperado(v("55.00"), v("0.00")));
    }

    @Test
    void esperadoNegativoQuandoAGavetaFicaNegativa() {
        assertEquals(v("-45.00"), FechamentoCalculo.esperado(v("-45.00"), v("0.00")));
    }

    @Test
    void diferencaEOContadoMenosOEsperado() {
        assertEquals(v("5.00"), FechamentoCalculo.diferenca(v("80.00"), v("75.00")));
        assertEquals(v("-5.00"), FechamentoCalculo.diferenca(v("70.00"), v("75.00")));
        assertEquals(v("0.00"), FechamentoCalculo.diferenca(v("75.00"), v("75.00")));
        assertEquals(v("45.00"), FechamentoCalculo.diferenca(v("0.00"), v("-45.00")));
    }

    @Test
    void situacaoPeloSinalDaDiferenca() {
        assertEquals(Situacao.SOBRA, FechamentoCalculo.situacao(v("5.00")));
        assertEquals(Situacao.FALTA, FechamentoCalculo.situacao(v("-5.00")));
        assertEquals(Situacao.EXATO, FechamentoCalculo.situacao(v("0.00")));
    }

    @Test
    void umCentavoParaCadaLado() {
        assertEquals(Situacao.SOBRA, FechamentoCalculo.situacao(v("0.01")));
        assertEquals(Situacao.FALTA, FechamentoCalculo.situacao(v("-0.01")));
    }

    @Test
    void zeroComEscalasDiferentesEExato() {
        assertEquals(Situacao.EXATO, FechamentoCalculo.situacao(v("0")));
        assertEquals(Situacao.EXATO, FechamentoCalculo.situacao(v("0.00")));
        assertEquals(Situacao.EXATO, FechamentoCalculo.situacao(v("75.0").subtract(v("75.00"))));
    }

    @Test
    void centavosSemPerdaDePrecisao() {
        BigDecimal esperado = FechamentoCalculo.esperado(v("0.10").add(v("0.20")), v("0.01"));
        assertEquals(v("0.31"), esperado);
        assertEquals(v("999999.99"), FechamentoCalculo.esperado(v("999999.98"), v("0.01")));
    }
}
