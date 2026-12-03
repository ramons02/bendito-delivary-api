package br.com.beneditofogao.business.dia;

/**
 * Um dia encerrado do histórico (HU-009). Leva todos os campos que a listagem da
 * HU-002 devolvia, com os mesmos valores, mais a diferença do fechamento gravada
 * pela HU-008 e a situação derivada dela. Os valores são texto decimal com duas
 * casas; {@code diferenca} e {@code situacao} são nulos quando o dia não tem valor
 * contado.
 */
public record HistoricoItemDTO(
        Long id,
        boolean ativo,
        String dataInicio,
        String horaInicio,
        String estado,
        String encerradoEm,
        boolean iniciadoEmDataAnterior,
        long totalLancamentos,
        String totalEntradas,
        String totalDespesas,
        String totalSangrias,
        String resultado,
        String diferenca,
        String situacao) {
}
