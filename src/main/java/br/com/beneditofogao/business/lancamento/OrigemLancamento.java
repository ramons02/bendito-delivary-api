package br.com.beneditofogao.business.lancamento;

/**
 * De onde veio o lançamento. A venda registrada pela tela é sempre MANUAL. A
 * venda automática do pedido, da HU-015, usa PEDIDO por dentro do back-end.
 */
public enum OrigemLancamento {
    MANUAL,
    PEDIDO
}
