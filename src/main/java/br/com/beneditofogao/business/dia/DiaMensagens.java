package br.com.beneditofogao.business.dia;

/**
 * Mensagens fixas das recusas do contrato da transição do dia. A tela reconhece
 * cada situação por estas mensagens, então elas ficam em um único lugar.
 */
public final class DiaMensagens {

    public static final String DIA_NAO_ENCONTRADO = "Dia não encontrado.";
    /** Detalhe pedido para o dia em andamento (HU-010): 422. */
    public static final String DIA_NAO_ENCERRADO = "Este dia ainda não foi encerrado.";
    public static final String SEM_DIA_EM_ANDAMENTO = "Não há dia em andamento para encerrar.";
    public static final String DIA_ID_OBRIGATORIO = "Informe o dia que está sendo encerrado.";
    public static final String DIA_SEM_MOVIMENTACOES =
            "Este dia não tem movimentações e não pode ser encerrado.";
    public static final String DIA_JA_ENCERRADO =
            "Este dia já foi encerrado. A tela foi atualizada para o dia em andamento.";
    public static final String DIA_ENCERRADO =
            "Este dia está encerrado e não aceita lançamentos. A tela foi atualizada para o dia em andamento.";

    private DiaMensagens() {
    }
}
