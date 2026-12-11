package br.com.beneditofogao.business.pedido;

import java.util.List;

/** Leitura da relação de itens vendidos. Não grava nada. */
public interface IItensVendidosRepository {

    /**
     * Soma por nome gravado a quantidade e o valor dos itens dos pedidos do dia cuja
     * venda ligada não está estornada, sem ordem garantida: quem ordena é o serviço.
     */
    List<ItemVendido> listarPorDia(Long diaId);
}
