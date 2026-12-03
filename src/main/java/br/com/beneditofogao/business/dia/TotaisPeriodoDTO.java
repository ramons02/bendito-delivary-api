package br.com.beneditofogao.business.dia;

/**
 * Totais do período do histórico, iguais à soma dos itens devolvidos. Os valores
 * são texto decimal com duas casas; sem itens, a quantidade é zero e os valores
 * são {@code "0.00"}.
 */
public record TotaisPeriodoDTO(
        long quantidadeDias,
        String totalEntradas,
        String totalDespesas,
        String totalSangrias,
        String resultado) {
}
