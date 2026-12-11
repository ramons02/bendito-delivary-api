package br.com.beneditofogao.business.pedido;

/**
 * Mensagens fixas das recusas do registro, da leitura e do cancelamento do pedido. A tela reconhece cada situação por
 * estas mensagens, então elas ficam em um único lugar. O prefixo entre colchetes das
 * mensagens de campo é acrescentado pelo GlobalExceptionHandler. As mensagens de canal,
 * forma de pagamento e valor recebido vêm de MensagensLancamento, sem cópia.
 */
public final class MensagensPedido {

    public static final String CLIENTE_OBRIGATORIO = "Informe o nome do cliente.";
    public static final String CLIENTE_LONGO = "O nome do cliente deve ter no máximo 60 caracteres.";
    public static final String TELEFONE_INVALIDO = "Informe o telefone com DDD, 10 ou 11 números.";
    public static final String ITENS_OBRIGATORIOS = "Adicione ao menos um item ao pedido.";
    public static final String ITEM_INVALIDO = "Item do cardápio inválido.";
    public static final String QUANTIDADE_INVALIDA =
            "A quantidade de cada item deve ser um número inteiro de 1 a 999.";
    public static final String ITEM_REPETIDO = "O mesmo item aparece mais de uma vez no pedido.";
    public static final String ITEM_INDISPONIVEL = "Um item escolhido não está mais disponível no cardápio.";
    public static final String TOTAL_INVALIDO = "Informe o total do pedido.";
    public static final String TOTAL_ACIMA_DO_LIMITE = "O total do pedido deve ser de no máximo R$ 99.999,99.";
    public static final String VALOR_RECEBIDO_MENOR_QUE_TOTAL = "O valor recebido é menor que o total do pedido.";
    public static final String OBSERVACAO_LONGA = "A observação deve ter no máximo 100 caracteres.";

    /** Recusa fora dos campos: o total recalculado diverge do total enviado. */
    public static final String PRECO_ALTERADO = "O preço de algum item mudou. Confira o total e registre de novo.";

    /** Leitura de um pedido: identificador inválido, inexistente ou de outro dia. */
    public static final String PEDIDO_NAO_ENCONTRADO = "Pedido não encontrado.";

    /** Cancelamento: a venda ligada já está estornada, por qualquer caminho. */
    public static final String PEDIDO_JA_CANCELADO = "Este pedido já foi cancelado.";

    private MensagensPedido() {
    }
}
