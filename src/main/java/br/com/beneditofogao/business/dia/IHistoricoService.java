package br.com.beneditofogao.business.dia;

public interface IHistoricoService {

    /**
     * Lista os dias encerrados do período, com os totais, a diferença de cada dia, a
     * data de hoje do restaurante e se o histórico está vazio, tudo do mesmo
     * instante. As datas chegam como texto e são interpretadas aqui; vazias ou
     * ausentes valem como não informadas. Não grava nada.
     */
    HistoricoDTO listar(String dataInicial, String dataFinal);
}
