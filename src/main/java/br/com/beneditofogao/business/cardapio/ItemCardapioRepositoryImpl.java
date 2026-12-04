package br.com.beneditofogao.business.cardapio;

import br.com.beneditofogao.core.repositories.AbstractRepository;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository("businessItemCardapioRepository")
public class ItemCardapioRepositoryImpl extends AbstractRepository<ItemCardapioModel>
        implements IItemCardapioRepository {

    public ItemCardapioRepositoryImpl(JdbcTemplate jdbc) {
        super(jdbc);
    }

    @Override
    protected String getTableName() {
        return "item_cardapio";
    }

    @Override
    protected RowMapper<ItemCardapioModel> getRowMapper() {
        return (rs, rowNum) -> {
            ItemCardapioModel m = new ItemCardapioModel();
            m.setId(rs.getLong("id"));
            m.setNome(rs.getString("nome"));
            m.setPreco(rs.getBigDecimal("preco"));
            m.setAtivo(rs.getBoolean("ativo"));
            Timestamp criacao = rs.getTimestamp("data_hora_criacao");
            if (criacao != null) {
                m.setDataHoraCriacao(new java.util.Date(criacao.getTime()));
            }
            return m;
        };
    }

    @Override
    public ItemCardapioModel salvar(ItemCardapioModel item) {
        String sql = "INSERT INTO item_cardapio (nome, preco, data_hora_criacao, ativo) VALUES (?, ?, ?, true)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            // A coluna do id é pedida de forma explícita: o driver do PostgreSQL devolve a linha
            // inteira com RETURN_GENERATED_KEYS, e o getKey() falharia.
            var ps = connection.prepareStatement(sql, new String[] {"id"});
            ps.setString(1, item.getNome());
            ps.setBigDecimal(2, item.getPreco());
            ps.setTimestamp(3, Timestamp.valueOf(LocalDateTime.now()));
            return ps;
        }, keyHolder);
        item.setId(keyHolder.getKey().longValue());
        item.setAtivo(true);
        return item;
    }

    @Override
    public boolean existeNomeIgual(String nome, Long idIgnorado) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM item_cardapio
                     WHERE lower(nome) = lower(?)
                       AND (CAST(? AS BIGINT) IS NULL OR id <> ?)
                )
                """, Boolean.class, nome, idIgnorado, idIgnorado));
    }

    @Override
    public void definirAtivo(Long id, boolean ativo) {
        jdbc.update("UPDATE item_cardapio SET ativo = ? WHERE id = ?", ativo, id);
    }

    /** Grava só o nome e o preço: a situação do item não muda na alteração. */
    @Override
    public void atualizar(ItemCardapioModel item) {
        jdbc.update("UPDATE item_cardapio SET nome = ?, preco = ? WHERE id = ?",
                item.getNome(), item.getPreco(), item.getId());
    }

    @Override
    public List<ItemCardapioModel> listarPorIdsParaPedido(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.query(connection -> {
            var ps = connection.prepareStatement("""
                    SELECT id, nome, preco, ativo, data_hora_criacao
                      FROM item_cardapio
                     WHERE id = ANY(?)
                     ORDER BY id
                       FOR SHARE
                    """);
            ps.setArray(1, connection.createArrayOf("bigint", ids.toArray()));
            return ps;
        }, getRowMapper());
    }
}
