package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;

/**
 * Recusa fixa de movimentação inexistente, de outro dia ou com identificador
 * inválido. O texto é o do contrato, e não o texto genérico montado pelo core.
 */
public class LancamentoNaoEncontradoException extends EntidadeNaoEncontradaException {

    private static final long serialVersionUID = 1L;

    public LancamentoNaoEncontradoException() {
        super("Lançamento", 0L);
    }

    @Override
    public String getMessage() {
        return MensagensLancamento.MOVIMENTACAO_NAO_ENCONTRADA;
    }
}
