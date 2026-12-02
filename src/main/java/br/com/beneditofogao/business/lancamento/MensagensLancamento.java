package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.business.dia.DiaMensagens;

/**
 * Mensagens fixas das recusas do registro de lançamento. A tela reconhece cada
 * situação por estas mensagens, então elas ficam em um único lugar. O prefixo
 * entre colchetes é acrescentado pelo GlobalExceptionHandler.
 */
public final class MensagensLancamento {

    public static final String TIPO_INVALIDO = "Informe o tipo do lançamento.";
    public static final String VALOR_INVALIDO = "Informe um valor válido, em reais.";
    public static final String VALOR_MAIOR_QUE_ZERO = "Informe um valor maior que zero.";
    public static final String VALOR_ACIMA_DO_LIMITE =
            "O valor da venda deve ser de no máximo R$ 99.999,99.";
    public static final String VALOR_CASAS_DECIMAIS = "Use no máximo duas casas decimais.";
    public static final String CANAL_OBRIGATORIO = "Escolha o canal de venda.";
    public static final String CANAL_INVALIDO = "Canal de venda inválido.";
    public static final String FORMA_PAGAMENTO_OBRIGATORIA = "Escolha a forma de pagamento.";
    public static final String FORMA_PAGAMENTO_INVALIDA = "Forma de pagamento inválida.";
    public static final String DESCRICAO_LONGA =
            "A descrição deve ter no máximo 80 caracteres.";

    public static final String VALOR_RECEBIDO_OBRIGATORIO =
            "Informe quanto o cliente entregou, em reais.";
    public static final String VALOR_RECEBIDO_SO_EM_DINHEIRO =
            "O valor recebido só vale para pagamento em dinheiro.";
    public static final String VALOR_RECEBIDO_INVALIDO =
            "Informe um valor recebido válido, em reais.";
    public static final String VALOR_RECEBIDO_CASAS_DECIMAIS = "Use no máximo duas casas decimais.";
    public static final String VALOR_RECEBIDO_ACIMA_DO_LIMITE =
            "O valor recebido deve ser de no máximo R$ 99.999,99.";
    public static final String VALOR_RECEBIDO_MENOR_QUE_VENDA =
            "O valor recebido é menor que o valor da venda.";

    public static final String DIA_NAO_ENCONTRADO = DiaMensagens.DIA_NAO_ENCONTRADO;
    public static final String DIA_ENCERRADO = DiaMensagens.DIA_ENCERRADO;

    private MensagensLancamento() {
    }
}
