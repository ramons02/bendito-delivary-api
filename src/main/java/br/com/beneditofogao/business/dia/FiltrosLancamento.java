package br.com.beneditofogao.business.dia;

/**
 * Condições SQL que classificam um lançamento para os totais do dia, conforme o
 * Artigo VIII. Ficam em um único lugar para que o resumo do dia, a leitura do dia
 * atual e o histórico somem do mesmo jeito. Usam os nomes de coluna da tabela
 * `lancamento` sem apelido.
 */
final class FiltrosLancamento {

    /** Toda venda. */
    static final String VENDA = "tipo = 'VENDA'";

    /** Venda paga em dinheiro. */
    static final String VENDA_EM_DINHEIRO = "tipo = 'VENDA' AND forma_pagamento = 'DINHEIRO'";

    /** Saída que não é sangria. */
    static final String DESPESA = "tipo = 'SAIDA' AND categoria <> 'SANGRIA'";

    /** Retirada de dinheiro da gaveta. Não é despesa. */
    static final String SANGRIA = "tipo = 'SAIDA' AND categoria = 'SANGRIA'";

    /** Saída cujo dinheiro saiu da gaveta, inclusive a sangria. */
    static final String SAIDA_DA_GAVETA = "tipo = 'SAIDA' AND origem_recurso = 'GAVETA'";

    /** Venda de uma forma de pagamento informada pelo código. */
    static String vendaNaForma(String codigoFormaPagamento) {
        return "tipo = 'VENDA' AND forma_pagamento = '" + codigoFormaPagamento + "'";
    }

    private FiltrosLancamento() {
    }
}
