package br.com.beneditofogao.business.dia;

import java.math.BigDecimal;

/**
 * Conta do fechamento do caixa, sem Spring nem banco. Decimais exatos, sem
 * arredondamento: o esperado é o dinheiro em gaveta mais o troco, e a diferença é
 * o contado menos o esperado (Art. VIII).
 */
public final class FechamentoCalculo {

    public enum Situacao { SOBRA, FALTA, EXATO }

    private FechamentoCalculo() {
    }

    public static BigDecimal esperado(BigDecimal dinheiroEmGaveta, BigDecimal trocoInicial) {
        return dinheiroEmGaveta.add(trocoInicial);
    }

    public static BigDecimal diferenca(BigDecimal valorContado, BigDecimal valorEsperado) {
        return valorContado.subtract(valorEsperado);
    }

    /** Compara pelo valor ({@code compareTo}), para que {@code 0.00} e {@code 0} sejam iguais. */
    public static Situacao situacao(BigDecimal diferenca) {
        int sinal = diferenca.compareTo(BigDecimal.ZERO);
        if (sinal > 0) {
            return Situacao.SOBRA;
        }
        return sinal < 0 ? Situacao.FALTA : Situacao.EXATO;
    }
}
