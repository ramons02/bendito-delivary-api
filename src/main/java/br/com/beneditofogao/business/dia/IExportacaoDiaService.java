package br.com.beneditofogao.business.dia;

public interface IExportacaoDiaService {

    /**
     * CSV dos dias encerrados do período, com a linha de total. As datas seguem o
     * filtro do histórico da HU-009; sem datas, todo o histórico.
     */
    ArquivoCsv exportarLista(String dataInicial, String dataFinal);

    /**
     * CSV do detalhe de um dia encerrado. O identificador é texto de dígitos ASCII;
     * qualquer outro formato, ou dia inexistente, é dia não encontrado. O dia em
     * andamento é recusado com {@link DiaMensagens#DIA_NAO_ENCERRADO}.
     */
    ArquivoCsv exportarDetalhe(String diaId);
}
