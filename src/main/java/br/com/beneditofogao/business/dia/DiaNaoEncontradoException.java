package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;

/**
 * Recusa fixa de dia inexistente ou com identificador inválido. O texto é o do
 * contrato, e não o texto genérico montado pelo core com o nome da entidade.
 */
public class DiaNaoEncontradoException extends EntidadeNaoEncontradaException {

    private static final long serialVersionUID = 1L;

    public DiaNaoEncontradoException() {
        super("Dia", 0L);
    }

    @Override
    public String getMessage() {
        return DiaMensagens.DIA_NAO_ENCONTRADO;
    }
}
