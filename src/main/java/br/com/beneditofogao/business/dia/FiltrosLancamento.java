package br.com.beneditofogao.business.dia;

/**
 * Condições SQL que classificam um lançamento para os totais do dia, conforme o
 * Artigo VIII. Ficam em um único lugar para que o resumo do dia, a leitura do dia
 * atual e o histórico somem do mesmo jeito. Usam os nomes de coluna da tabela
 * `lancamento` sem apelido. Todas excluem o lançamento estornado, que não entra
 * em nenhum total; a contagem de lançamentos não usa estas condições e continua
 * contando todos.
 */
final class FiltrosLancamento {

    /** Lançamento que não foi estornado. */
    static final String NAO_ESTORNADO = "estornado_em IS NULL";

    /** Toda venda. */
    static final String VENDA = "tipo = 'VENDA' AND " + NAO_ESTORNADO;

    /** Venda paga em dinheiro. */
    static final String VENDA_EM_DINHEIRO = "tipo = 'VENDA' AND forma_pagamento = 'DINHEIRO' AND " + NAO_ESTORNADO;

    /** Saída que não é sangria. */
    static final String DESPESA = "tipo = 'SAIDA' AND categoria <> 'SANGRIA' AND " + NAO_ESTORNADO;

    /** Retirada de dinheiro da gaveta. Não é despesa. */
    static final String SANGRIA = "tipo = 'SAIDA' AND categoria = 'SANGRIA' AND " + NAO_ESTORNADO;

    /** Saída cujo dinheiro saiu da gaveta, inclusive a sangria. */
    static final String SAIDA_DA_GAVETA = "tipo = 'SAIDA' AND origem_recurso = 'GAVETA' AND " + NAO_ESTORNADO;

    /** Venda de uma forma de pagamento informada pelo código. */
    static String vendaNaForma(String codigoFormaPagamento) {
        return "tipo = 'VENDA' AND forma_pagamento = '" + codigoFormaPagamento + "' AND " + NAO_ESTORNADO;
    }

    private FiltrosLancamento() {
    }
}
