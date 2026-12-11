package br.com.beneditofogao.business.lancamento;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Regra do texto decimal dos valores em reais recebidos pelas rotas de escrita. Cada
 * verificação é um método separado, para que quem valida escolha a ordem e a mensagem
 * de cada uma: formato, casas decimais, maior que zero e teto.
 */
public final class ValorDecimalFormato {

    /** Teto de um valor em reais: R$ 99.999,99. */
    public static final BigDecimal TETO = new BigDecimal("99999.99");

    /**
     * Sinal de menos opcional, dígitos ASCII e ponto com dígitos opcionais. Sem sinal de
     * mais, sem notação científica e sem separador de milhar.
     */
    private static final Pattern VALOR_DECIMAL = Pattern.compile("-?[0-9]+(\\.[0-9]*)?");

    private ValorDecimalFormato() {
    }

    /**
     * Apara as pontas e interpreta o texto. Devolve vazio quando o texto é nulo ou não
     * segue o formato. Não confere casas, sinal nem teto.
     */
    public static Optional<BigDecimal> ler(String texto) {
        if (texto == null) {
            return Optional.empty();
        }
        String aparado = texto.trim();
        if (!VALOR_DECIMAL.matcher(aparado).matches()) {
            return Optional.empty();
        }
        try {
            return Optional.of(new BigDecimal(aparado));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    /** No máximo duas casas decimais, contadas como foram escritas. */
    public static boolean casasDecimaisValidas(BigDecimal valor) {
        return valor.scale() <= 2;
    }

    public static boolean maiorQueZero(BigDecimal valor) {
        return valor.compareTo(BigDecimal.ZERO) > 0;
    }

    public static boolean dentroDoTeto(BigDecimal valor) {
        return valor.compareTo(TETO) <= 0;
    }
}
