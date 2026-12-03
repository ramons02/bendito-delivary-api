package br.com.beneditofogao.business.dia;

/**
 * Resultado da conferência do caixa. Os valores são texto decimal com duas casas,
 * com o sinal de menos nos negativos. Nada disto é gravado na conferência.
 */
public record ConferenciaDTO(Long diaId, String trocoInicial, String valorEsperado,
                             String valorContado, String diferenca, String situacao) {
}
