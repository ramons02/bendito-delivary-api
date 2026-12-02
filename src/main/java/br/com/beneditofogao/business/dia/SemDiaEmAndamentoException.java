package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;

/**
 * Recusa fixa quando não existe dia em andamento para encerrar.
 */
public class SemDiaEmAndamentoException extends EntidadeNaoEncontradaException {

    public SemDiaEmAndamentoException() {
        super("Dia em andamento", 0L);
    }

    @Override
    public String getMessage() {
        return DiaMensagens.SEM_DIA_EM_ANDAMENTO;
    }
}
