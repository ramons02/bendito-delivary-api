package br.com.beneditofogao.business.dia;

public interface IExportacaoDiaService {

    /**
     * CSV dos dias encerrados do período, com a linha de total. As datas seguem o
     * filtro do histórico da HU-009; sem datas, todo o histórico.
     */
    ArquivoCsv exportarLista(String dataInicial, String dataFinal);
}
