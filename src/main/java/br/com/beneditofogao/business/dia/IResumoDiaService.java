package br.com.beneditofogao.business.dia;

public interface IResumoDiaService {

    /**
     * Devolve o resumo do dia informado, em andamento ou encerrado. O identificador
     * é texto de dígitos ASCII; qualquer outro formato é dia não encontrado.
     */
    ResumoDiaDTO obterResumo(String diaId);
}
