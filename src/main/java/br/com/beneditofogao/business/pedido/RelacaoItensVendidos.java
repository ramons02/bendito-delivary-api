package br.com.beneditofogao.business.pedido;

import java.math.BigDecimal;
import java.util.List;

/**
 * Relação de itens vendidos de um dia, já ordenada, com o total somado pelo servidor. A
 * mesma relação alimenta a aba de pedidos, o detalhe do dia encerrado e o CSV do detalhe.
 */
public record RelacaoItensVendidos(List<ItemVendido> itens, int quantidadeTotal, BigDecimal valorTotal) {

    public RelacaoItensVendidos {
        itens = List.copyOf(itens);
    }

    /** Dia sem pedido não cancelado: lista vazia, total zerado. */
    public static RelacaoItensVendidos vazia() {
        return new RelacaoItensVendidos(List.of(), 0, BigDecimal.ZERO);
    }
}
