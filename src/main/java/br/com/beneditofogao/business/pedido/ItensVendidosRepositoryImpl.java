package br.com.beneditofogao.business.pedido;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Soma os itens dos pedidos do dia pelo nome e pelo preço gravados no registro, nunca
 * pelo cardápio. O pedido cancelado é o que tem a venda ligada estornada, e as vendas
 * sem pedido ficam de fora pela junção.
 */
@Repository
public class ItensVendidosRepositoryImpl implements IItensVendidosRepository {

    private static final String SQL_RELACAO = """
            SELECT ip.nome,
                   SUM(ip.quantidade) AS quantidade,
                   SUM(ip.preco_unitario * ip.quantidade) AS valor
              FROM item_pedido ip
              JOIN pedido p ON p.id = ip.pedido_id
              JOIN lancamento l ON l.id = p.lancamento_id
             WHERE p.dia_id = ?
               AND l.estornado_em IS NULL
             GROUP BY ip.nome
            """;

    private final JdbcTemplate jdbc;

    public ItensVendidosRepositoryImpl(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ItemVendido> listarPorDia(Long diaId) {
        return jdbc.query(SQL_RELACAO, (rs, rowNum) -> new ItemVendido(
                rs.getString("nome"),
                rs.getInt("quantidade"),
                rs.getBigDecimal("valor")), diaId);
    }
}
