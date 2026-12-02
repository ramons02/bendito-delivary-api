package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.business.lancamento.FormaPagamento;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Lê as somas do resumo do dia em uma única instrução agregada sobre
 * `lancamento`. As condições vêm de {@link FiltrosLancamento}, as mesmas da
 * leitura do dia atual e do histórico.
 */
@Repository
public class ResumoDiaRepositoryImpl implements IResumoDiaRepository {

    /** As formas digitais, na ordem do contrato. */
    static final List<FormaPagamento> FORMAS_DIGITAIS = List.of(
            FormaPagamento.PIX,
            FormaPagamento.CARTAO_CREDITO,
            FormaPagamento.CARTAO_DEBITO,
            FormaPagamento.VOUCHER_VR,
            FormaPagamento.PAGO_ONLINE_APP);

    private static final String SQL = """
            SELECT COALESCE(SUM(valor) FILTER (WHERE %s), 0) AS vendas_em_dinheiro,
                   %s,
                   COALESCE(SUM(valor) FILTER (WHERE %s), 0) AS total_entradas,
                   COALESCE(SUM(valor) FILTER (WHERE %s), 0) AS despesas,
                   COALESCE(SUM(valor) FILTER (WHERE %s), 0) AS sangrias,
                   COALESCE(SUM(valor) FILTER (WHERE %s), 0) AS saidas_da_gaveta
            FROM lancamento
            WHERE dia_id = ? AND ativo = true
            """.formatted(
            FiltrosLancamento.VENDA_EM_DINHEIRO,
            FORMAS_DIGITAIS.stream()
                    .map(forma -> "COALESCE(SUM(valor) FILTER (WHERE "
                            + FiltrosLancamento.vendaNaForma(forma.name()) + "), 0) AS "
                            + coluna(forma))
                    .collect(Collectors.joining(",\n                   ")),
            FiltrosLancamento.VENDA,
            FiltrosLancamento.DESPESA,
            FiltrosLancamento.SANGRIA,
            FiltrosLancamento.SAIDA_DA_GAVETA);

    private final JdbcTemplate jdbc;

    public ResumoDiaRepositoryImpl(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public ResumoDiaTotais somarTotais(Long diaId) {
        return jdbc.queryForObject(SQL, (rs, rowNum) -> {
            Map<FormaPagamento, BigDecimal> porForma = new EnumMap<>(FormaPagamento.class);
            for (FormaPagamento forma : FORMAS_DIGITAIS) {
                porForma.put(forma, rs.getBigDecimal(coluna(forma)));
            }
            return new ResumoDiaTotais(
                    rs.getBigDecimal("vendas_em_dinheiro"),
                    porForma,
                    rs.getBigDecimal("total_entradas"),
                    rs.getBigDecimal("despesas"),
                    rs.getBigDecimal("sangrias"),
                    rs.getBigDecimal("saidas_da_gaveta"));
        }, diaId);
    }

    private static String coluna(FormaPagamento forma) {
        return "forma_" + forma.name().toLowerCase();
    }
}
