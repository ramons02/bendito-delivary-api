package br.com.beneditofogao.business.dia;

import java.math.BigDecimal;

/**
 * Os quatro valores do fechamento gravados no dia pela HU-008. Todos nulos quando
 * o dia foi encerrado sem a conferência.
 */
public record FechamentoValores(BigDecimal trocoInicial, BigDecimal valorEsperado,
                                BigDecimal valorContado, BigDecimal diferenca) {

    /** Fechamento de um dia sem conferência: os quatro valores nulos. */
    public static FechamentoValores semConferencia() {
        return new FechamentoValores(null, null, null, null);
    }

    /** Se o dia teve a conferência da HU-008, reconhecida pela diferença gravada. */
    public boolean conferido() {
        return diferenca != null;
    }
}
