package br.com.beneditofogao.business.cardapio;

/**
 * Mensagens fixas das recusas do cardápio. A tela reconhece cada situação por estas
 * mensagens, então elas ficam em um único lugar. As mensagens de campo são guardadas
 * sem o prefixo, e o campo fica à parte: o prefixo entre colchetes é acrescentado pelo
 * GlobalExceptionHandler.
 */
public final class MensagensCardapio {

    public static final String CAMPO_NOME = "nome";
    public static final String CAMPO_PRECO = "preco";
    public static final String CAMPO_INATIVOS = "inativos";

    public static final String NOME_OBRIGATORIO = "Informe o nome do item.";
    public static final String NOME_LONGO = "O nome do item deve ter no máximo 60 caracteres.";
    public static final String NOME_REPETIDO = "Já existe um item com esse nome.";

    public static final String PRECO_INVALIDO = "Informe um preço válido, em reais.";
    public static final String PRECO_CASAS_DECIMAIS = "Use no máximo duas casas decimais.";
    public static final String PRECO_MAIOR_QUE_ZERO = "Informe um preço maior que zero.";
    public static final String PRECO_ACIMA_DO_LIMITE = "O preço deve ser de no máximo R$ 99.999,99.";

    public static final String INATIVOS_INVALIDO = "Informe true ou false.";

    public static final String ITEM_NAO_ENCONTRADO = "Item do cardápio não encontrado.";

    private MensagensCardapio() {
    }
}
