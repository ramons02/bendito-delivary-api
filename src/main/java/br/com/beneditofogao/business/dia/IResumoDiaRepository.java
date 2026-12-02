package br.com.beneditofogao.business.dia;

public interface IResumoDiaRepository {

    /** Soma os lançamentos ativos do dia informado, com zero quando não há nenhum. */
    ResumoDiaTotais somarTotais(Long diaId);
}
