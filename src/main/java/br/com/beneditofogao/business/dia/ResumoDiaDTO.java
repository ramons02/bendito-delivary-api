package br.com.beneditofogao.business.dia;

import java.util.List;

/**
 * Resumo de um dia de caixa para o painel. Os valores são texto decimal com duas
 * casas e os negativos levam o sinal de menos. Todos vêm do mesmo instante.
 */
public record ResumoDiaDTO(
        Long diaId,
        String estado,
        String dataInicio,
        String horaInicio,
        String vendasEmDinheiro,
        String saidasDaGaveta,
        String dinheiroEmGaveta,
        String recebimentosDigitais,
        List<FormaPagamentoTotalDTO> porFormaPagamento,
        String totalEntradas,
        String despesas,
        String sangrias,
        String resultado,
        boolean dinheiroEmGavetaNegativo,
        boolean resultadoNegativo) {
}
