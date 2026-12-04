package br.com.beneditofogao.business.dia;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Lê os valores do fechamento de um dia encerrado e os pedidos dele. Fica separado
 * do {@code DiaRepositoryImpl} para que o repositório do dia não passe a conhecer
 * os pedidos.
 */
@Repository
public class DetalheDiaRepositoryImpl implements IDetalheDiaRepository {

    private static final String SQL_FECHAMENTO = """
            SELECT troco_inicial, valor_esperado, valor_contado, diferenca
            FROM dia
            WHERE id = ?
            """;

    /**
     * Um pedido por linha, com a quantidade de itens somada, a forma de pagamento e o
     * valor da venda ligada e o cancelado pelo estorno dela.
     */
    private static final String SQL_PEDIDOS = """
            SELECT p.id, p.numero, p.registrado_em, p.cliente,
                   COALESCE(SUM(ip.quantidade), 0) AS quantidade_itens,
                   l.forma_pagamento, l.valor, l.estornado_em IS NOT NULL AS cancelado
              FROM pedido p
              JOIN lancamento l ON l.id = p.lancamento_id
              LEFT JOIN item_pedido ip ON ip.pedido_id = p.id
             WHERE p.dia_id = ?
             GROUP BY p.id, p.numero, p.registrado_em, p.cliente, l.forma_pagamento, l.valor, l.estornado_em
             ORDER BY p.registrado_em DESC, p.numero DESC
            """;

    private final JdbcTemplate jdbc;
    private final ZoneId fuso;

    public DetalheDiaRepositoryImpl(JdbcTemplate jdbc, @Value("${app.fuso:America/Sao_Paulo}") String fuso) {
        this.jdbc = jdbc;
        this.fuso = ZoneId.of(fuso);
    }

    @Override
    public FechamentoValores buscarFechamento(Long diaId) {
        List<FechamentoValores> linhas = jdbc.query(SQL_FECHAMENTO, (rs, rowNum) -> new FechamentoValores(
                rs.getBigDecimal("troco_inicial"),
                rs.getBigDecimal("valor_esperado"),
                rs.getBigDecimal("valor_contado"),
                rs.getBigDecimal("diferenca")), diaId);
        return linhas.isEmpty() ? FechamentoValores.semConferencia() : linhas.get(0);
    }

    /**
     * Do mais recente para o mais antigo e, no mesmo instante, pelo número decrescente.
     * O momento do registro sai no fuso do restaurante, sem frações de segundo.
     */
    @Override
    public List<PedidoDetalheDTO> listarPedidos(Long diaId) {
        return jdbc.query(SQL_PEDIDOS, (rs, rowNum) -> {
            OffsetDateTime registradoEm = rs.getObject("registrado_em", OffsetDateTime.class);
            return new PedidoDetalheDTO(
                    rs.getLong("id"),
                    rs.getInt("numero"),
                    registradoEm == null
                            ? null
                            : registradoEm.atZoneSameInstant(fuso).toOffsetDateTime().withNano(0)
                                    .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                    rs.getString("cliente"),
                    rs.getInt("quantidade_itens"),
                    rs.getString("forma_pagamento"),
                    DetalheDiaMapper.valor(rs.getBigDecimal("valor")),
                    rs.getBoolean("cancelado"));
        }, diaId);
    }
}
