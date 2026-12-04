package br.com.beneditofogao.business.pedido;

import java.math.BigDecimal;

/**
 * Um item da relação de itens vendidos de um dia: o nome gravado no pedido, a soma das
 * quantidades e a soma dos subtotais pelos preços gravados, só dos pedidos cuja venda
 * ligada não está estornada. Calculado a cada leitura, nunca gravado.
 */
public record ItemVendido(String nome, int quantidade, BigDecimal valor) {
}
