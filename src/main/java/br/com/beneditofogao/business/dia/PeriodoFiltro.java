package br.com.beneditofogao.business.dia;

import java.time.LocalDate;

/**
 * Período do histórico pela data de início do dia, com as duas pontas incluídas.
 * Cada ponta é opcional: nula vale como não informada. Data inicial posterior à
 * final é aceita e não encontra nenhum dia.
 */
public record PeriodoFiltro(LocalDate dataInicial, LocalDate dataFinal) {

    public static PeriodoFiltro semFiltro() {
        return new PeriodoFiltro(null, null);
    }
}
