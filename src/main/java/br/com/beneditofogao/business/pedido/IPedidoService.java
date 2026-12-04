package br.com.beneditofogao.business.pedido;

public interface IPedidoService {

    /**
     * Registra o pedido no dia em andamento e lança a venda ligada, com origem PEDIDO,
     * na mesma transação: ou tudo é gravado, ou nada.
     */
    PedidoDTO registrar(String diaId, PedidoEntradaDTO entrada);

    /**
     * Lê um pedido do dia, em andamento ou encerrado, com o cancelado da venda ligada.
     * Só lê: não grava nada.
     */
    PedidoDTO buscar(String diaId, String pedidoId);
}
