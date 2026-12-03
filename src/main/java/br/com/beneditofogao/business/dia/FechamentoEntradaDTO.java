package br.com.beneditofogao.business.dia;

/**
 * Corpo da conferência e do encerramento do caixa. Os valores chegam como texto,
 * para que o formato seja conferido pela validação e não pela leitura do JSON.
 * O {@code valorEsperado} só é usado no encerramento e é ignorado na conferência.
 */
public record FechamentoEntradaDTO(String diaId, String valorContado, String trocoInicial,
                                   String valorEsperado) {

    public static FechamentoEntradaDTO vazia() {
        return new FechamentoEntradaDTO(null, null, null, null);
    }
}
