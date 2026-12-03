package br.com.beneditofogao.business.dia;

/**
 * Mensagens fixas da conferência e do encerramento do caixa. As de campo são
 * lançadas com o nome do campo, e a resposta leva o texto como
 * {@code [campo] mensagem}; a tela reconhece cada recusa por este texto.
 */
public final class FechamentoMensagens {

    public static final String CAMPO_VALOR_CONTADO = "valorContado";
    public static final String CAMPO_TROCO_INICIAL = "trocoInicial";
    public static final String CAMPO_VALOR_ESPERADO = "valorEsperado";

    public static final String VALOR_CONTADO_INVALIDO = "Informe o valor contado na gaveta.";
    public static final String VALOR_CONTADO_CASAS = "Use no máximo duas casas decimais.";
    public static final String VALOR_CONTADO_TETO =
            "O valor contado deve ser de no máximo R$ 999.999,99.";
    public static final String TROCO_INICIAL_INVALIDO = "Informe um valor válido ou deixe em branco.";
    public static final String TROCO_INICIAL_CASAS = "Use no máximo duas casas decimais.";
    public static final String TROCO_INICIAL_TETO =
            "O troco que estava na gaveta deve ser de no máximo R$ 999.999,99.";
    public static final String VALOR_ESPERADO_INVALIDO = "Confira o caixa antes de confirmar o fechamento.";
    public static final String CONFERENCIA_DESATUALIZADA =
            "Os lançamentos do dia mudaram depois da conferência. Confira o caixa de novo.";

    private FechamentoMensagens() {
    }

    /** Texto completo da resposta de uma recusa de campo, como o {@code GlobalExceptionHandler} o monta. */
    public static String comCampo(String campo, String mensagem) {
        return "[" + campo + "] " + mensagem;
    }
}
