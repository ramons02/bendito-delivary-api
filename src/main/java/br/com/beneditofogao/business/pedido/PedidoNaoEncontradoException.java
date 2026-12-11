package br.com.beneditofogao.business.pedido;

import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;

/**
 * Recusa fixa da leitura de um pedido inexistente, de outro dia ou com identificador
 * inválido. O texto é o do contrato, e não o texto genérico montado pelo core.
 */
public class PedidoNaoEncontradoException extends EntidadeNaoEncontradaException {

    private static final long serialVersionUID = 1L;

    public PedidoNaoEncontradoException() {
        super("Pedido", 0L);
    }

    @Override
    public String getMessage() {
        return MensagensPedido.PEDIDO_NAO_ENCONTRADO;
    }
}
