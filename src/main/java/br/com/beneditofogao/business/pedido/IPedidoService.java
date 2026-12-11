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

    /**
     * Lista os pedidos do dia, em andamento ou encerrado, com o estado do dia e o
     * cancelado de cada pedido. Só lê: não grava nada.
     */
    PedidosDiaDTO listar(String diaId);

    /**
     * Cancela o pedido do dia em andamento estornando a venda ligada pelo estorno da
     * movimentação, na mesma transação, e devolve o pedido já cancelado.
     */
    PedidoDTO cancelar(String diaId, String pedidoId);
}
