package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.business.lancamento.FormaPagamento;
import java.math.BigDecimal;
import java.util.Map;

/**
 * Somas dos lançamentos de um dia, lidas em uma única consulta. Não traz o valor
 * recebido nem o troco das vendas, que nunca entram nos totais.
 *
 * @param porFormaDigital soma das vendas de cada forma digital, com zero quando
 *                        não houve venda
 */
public record ResumoDiaTotais(
        BigDecimal vendasEmDinheiro,
        Map<FormaPagamento, BigDecimal> porFormaDigital,
        BigDecimal totalEntradas,
        BigDecimal despesas,
        BigDecimal sangrias,
        BigDecimal saidasDaGaveta) {

    public BigDecimal totalDaForma(FormaPagamento forma) {
        return porFormaDigital.getOrDefault(forma, BigDecimal.ZERO);
    }
}
