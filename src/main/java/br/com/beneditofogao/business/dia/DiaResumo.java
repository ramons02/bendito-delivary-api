package br.com.beneditofogao.business.dia;

import java.math.BigDecimal;

/**
 * Valores calculados de um dia a partir dos lançamentos. O resultado é o total
 * de entradas menos as despesas, sem a sangria, conforme o Artigo VIII.
 */
public record DiaResumo(
        long totalLancamentos,
        BigDecimal totalEntradas,
        BigDecimal totalDespesas,
        BigDecimal totalSangrias,
        BigDecimal resultado) {

    public static DiaResumo vazio() {
        return new DiaResumo(0L, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
