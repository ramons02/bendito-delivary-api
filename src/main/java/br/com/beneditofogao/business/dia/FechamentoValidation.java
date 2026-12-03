package br.com.beneditofogao.business.dia;

import static br.com.beneditofogao.business.dia.FechamentoMensagens.CAMPO_TROCO_INICIAL;
import static br.com.beneditofogao.business.dia.FechamentoMensagens.CAMPO_VALOR_CONTADO;
import static br.com.beneditofogao.business.dia.FechamentoMensagens.CAMPO_VALOR_ESPERADO;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Valores da conferência e do encerramento do caixa. Usa o formato de valor da
 * HU-003 (sinal de menos opcional, dígitos, ponto com dígitos opcionais) e, dentro
 * de cada valor, confere formato, casas decimais, não negativo e teto, nesta ordem.
 */
@Component
public class FechamentoValidation implements IFechamentoValidation {

    static final BigDecimal TETO = new BigDecimal("999999.99");
    private static final Pattern VALOR_DECIMAL = Pattern.compile("-?\\d+(\\.\\d*)?");

    @Override
    public ValoresFechamento validar(FechamentoEntradaDTO entrada, boolean exigirEsperado) {
        BigDecimal contado = valorLimitado(entrada.valorContado(), CAMPO_VALOR_CONTADO,
                FechamentoMensagens.VALOR_CONTADO_INVALIDO, FechamentoMensagens.VALOR_CONTADO_CASAS,
                FechamentoMensagens.VALOR_CONTADO_TETO);

        BigDecimal troco = BigDecimal.ZERO.setScale(2);
        if (entrada.trocoInicial() != null && !entrada.trocoInicial().isBlank()) {
            troco = valorLimitado(entrada.trocoInicial(), CAMPO_TROCO_INICIAL,
                    FechamentoMensagens.TROCO_INICIAL_INVALIDO, FechamentoMensagens.TROCO_INICIAL_CASAS,
                    FechamentoMensagens.TROCO_INICIAL_TETO);
        }

        BigDecimal esperado = null;
        if (exigirEsperado) {
            esperado = ler(entrada.valorEsperado());
            if (esperado == null || esperado.scale() > 2) {
                throw new FieldValidationException(CAMPO_VALOR_ESPERADO,
                        FechamentoMensagens.VALOR_ESPERADO_INVALIDO);
            }
            esperado = duasCasas(esperado);
        }
        return new ValoresFechamento(contado, troco, esperado);
    }

    private BigDecimal valorLimitado(String texto, String campo, String invalido, String casas, String teto) {
        BigDecimal valor = ler(texto);
        if (valor == null) {
            throw new FieldValidationException(campo, invalido);
        }
        if (valor.scale() > 2) {
            throw new FieldValidationException(campo, casas);
        }
        if (valor.signum() < 0) {
            throw new FieldValidationException(campo, invalido);
        }
        if (valor.compareTo(TETO) > 0) {
            throw new FieldValidationException(campo, teto);
        }
        return duasCasas(valor);
    }

    /** Devolve nulo quando o texto está ausente ou fora do formato. */
    private static BigDecimal ler(String texto) {
        if (texto == null) {
            return null;
        }
        String aparado = texto.trim();
        if (!VALOR_DECIMAL.matcher(aparado).matches()) {
            return null;
        }
        return new BigDecimal(aparado);
    }

    private static BigDecimal duasCasas(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.UNNECESSARY);
    }
}
