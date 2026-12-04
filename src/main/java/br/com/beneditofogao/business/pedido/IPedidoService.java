package br.com.beneditofogao.business.pedido;

public interface IPedidoService {

    /**
     * Registra o pedido no dia em andamento e lança a venda ligada, com origem PEDIDO,
     * na mesma transação: ou tudo é gravado, ou nada.
     */
    PedidoDTO registrar(String diaId, PedidoEntradaDTO entrada);
}
