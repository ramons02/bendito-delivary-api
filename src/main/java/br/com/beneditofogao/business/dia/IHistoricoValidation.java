package br.com.beneditofogao.business.dia;

public interface IHistoricoValidation {

    /**
     * Interpreta as datas recebidas como texto, a inicial antes da final. Ausente ou
     * vazia vale como não informada; fora de {@code AAAA-MM-DD} ou inexistente no
     * calendário lança a recusa fixa da data.
     */
    PeriodoFiltro interpretar(String dataInicial, String dataFinal);
}
