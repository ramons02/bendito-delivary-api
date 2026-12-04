package br.com.beneditofogao.business.cardapio;

/**
 * Corpo do cadastro e da alteração de um item, como chega na rota: nome e preço em
 * texto. O preço só vira número depois de validado, para que um texto inválido receba a
 * mensagem do campo, e não um erro de leitura do corpo. Campos desconhecidos, inclusive
 * {@code id} e {@code ativo}, são ignorados.
 */
public record ItemCardapioEntrada(String nome, String preco) {
}
