package br.com.beneditofogao.business.cardapio;

import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;

/**
 * Recusa fixa de item inexistente ou com identificador fora do formato. O texto é o do
 * contrato, e não o texto genérico montado pelo core.
 */
public class ItemCardapioNaoEncontradoException extends EntidadeNaoEncontradaException {

    private static final long serialVersionUID = 1L;

    public ItemCardapioNaoEncontradoException() {
        super("Item do cardápio", 0L);
    }

    @Override
    public String getMessage() {
        return MensagensCardapio.ITEM_NAO_ENCONTRADO;
    }
}
