package br.com.beneditofogao.business.dia;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;

/**
 * Uma linha do CSV da lista de dias encerrados (HU-011). Os quatro valores do
 * fechamento (HU-008) são nulos quando o dia foi encerrado sem a conferência.
 */
public record LinhaExportacaoLista(
        LocalDate dataInicio,
        LocalTime horaInicio,
        OffsetDateTime encerradoEm,
        BigDecimal trocoInicial,
        BigDecimal totalEntradas,
        BigDecimal despesas,
        BigDecimal sangrias,
        BigDecimal resultado,
        BigDecimal valorEsperado,
        BigDecimal valorContado,
        BigDecimal diferenca) {

    /**
     * Monta a linha a partir da leitura do histórico (HU-009), que já traz o dia com
     * os campos do fechamento e as somas dos lançamentos não estornados.
     */
    public static LinhaExportacaoLista de(IDiaRepository.DiaComResumo item) {
        DiaModel dia = item.dia();
        DiaResumo resumo = item.resumo();
        return new LinhaExportacaoLista(dia.getDataInicio(), dia.getHoraInicio(), dia.getEncerradoEm(),
                dia.getTrocoInicial(), resumo.totalEntradas(), resumo.totalDespesas(),
                resumo.totalSangrias(), resumo.resultado(), dia.getValorEsperado(),
                dia.getValorContado(), dia.getDiferenca());
    }
}
