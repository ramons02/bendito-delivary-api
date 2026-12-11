package br.com.beneditofogao.business.pedido;

import br.com.beneditofogao.business.lancamento.CanalVenda;
import br.com.beneditofogao.business.lancamento.FormaPagamento;
import br.com.beneditofogao.business.lancamento.LancamentoModel;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository("businessPedidoRepository")
public class PedidoRepositoryImpl implements IPedidoRepository {

    private final JdbcTemplate jdbc;
    private final ZoneId fuso;

    public PedidoRepositoryImpl(JdbcTemplate jdbc, @Value("${app.fuso:America/Sao_Paulo}") String fuso) {
        this.jdbc = jdbc;
        this.fuso = ZoneId.of(fuso);
    }

    @Override
    public int proximoNumero(Long diaId) {
        Integer numero = jdbc.queryForObject(
                "SELECT COALESCE(MAX(numero), 0) + 1 FROM pedido WHERE dia_id = ?", Integer.class, diaId);
        return numero == null ? 1 : numero;
    }

    @Override
    public PedidoModel inserir(PedidoModel pedido) {
        String sql = """
                INSERT INTO pedido
                    (dia_id, numero, lancamento_id, cliente, telefone, observacao,
                     registrado_em, data_hora_criacao, ativo)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, true)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            // A coluna do id é pedida de forma explícita: o driver do PostgreSQL devolve a linha
            // inteira com RETURN_GENERATED_KEYS, e o getKey() falharia.
            var ps = connection.prepareStatement(sql, new String[] {"id"});
            ps.setLong(1, pedido.getDiaId());
            ps.setInt(2, pedido.getNumero());
            ps.setLong(3, pedido.getLancamentoId());
            ps.setString(4, pedido.getCliente());
            textoOuNulo(ps, 5, pedido.getTelefone());
            textoOuNulo(ps, 6, pedido.getObservacao());
            ps.setObject(7, pedido.getRegistradoEm());
            ps.setTimestamp(8, Timestamp.valueOf(LocalDateTime.now()));
            return ps;
        }, keyHolder);
        pedido.setId(keyHolder.getKey().longValue());
        pedido.setAtivo(true);
        return pedido;
    }

    private static void textoOuNulo(PreparedStatement ps, int indice, String texto)
            throws SQLException {
        if (texto == null) {
            ps.setNull(indice, Types.VARCHAR);
        } else {
            ps.setString(indice, texto);
        }
    }

    @Override
    public void inserirItens(Long pedidoId, List<ItemPedidoModel> itens) {
        List<Object[]> linhas = new ArrayList<>();
        for (int i = 0; i < itens.size(); i++) {
            ItemPedidoModel item = itens.get(i);
            item.setPedidoId(pedidoId);
            item.setPosicao(i + 1);
            linhas.add(new Object[] {
                pedidoId, item.getPosicao(), item.getItemCardapioId(), item.getNome(),
                item.getPrecoUnitario(), item.getQuantidade()
            });
        }
        jdbc.batchUpdate("""
                INSERT INTO item_pedido
                    (pedido_id, posicao, item_cardapio_id, nome, preco_unitario, quantidade)
                VALUES (?, ?, ?, ?, ?, ?)
                """, linhas);
    }

    @Override
    public Optional<PedidoModel> buscarPorId(Long id) {
        Optional<PedidoModel> pedido = jdbc.query("""
                SELECT id, dia_id, numero, lancamento_id, cliente, telefone, observacao,
                       registrado_em, data_hora_criacao, ativo
                  FROM pedido
                 WHERE id = ?
                """, pedidoMapper(), id).stream().findFirst();
        pedido.ifPresent(this::carregarItens);
        return pedido;
    }

    @Override
    public Optional<PedidoModel> buscarPorIdNoDia(Long pedidoId, Long diaId) {
        Optional<PedidoModel> pedido = jdbc.query("""
                SELECT id, dia_id, numero, lancamento_id, cliente, telefone, observacao,
                       registrado_em, data_hora_criacao, ativo
                  FROM pedido
                 WHERE id = ? AND dia_id = ?
                """, pedidoMapper(), pedidoId, diaId).stream().findFirst();
        pedido.ifPresent(this::carregarItens);
        return pedido;
    }

    @Override
    public List<PedidoComVenda> listarPorDia(Long diaId) {
        RowMapper<PedidoModel> pedidos = pedidoMapper();
        return jdbc.query("""
                SELECT p.id, p.dia_id, p.numero, p.lancamento_id, p.cliente, p.telefone, p.observacao,
                       p.registrado_em, p.data_hora_criacao, p.ativo,
                       l.valor AS venda_valor, l.canal AS venda_canal,
                       l.forma_pagamento AS venda_forma_pagamento,
                       l.valor_recebido AS venda_valor_recebido, l.troco AS venda_troco,
                       l.estornado_em AS venda_estornado_em
                  FROM pedido p
                  JOIN lancamento l ON l.id = p.lancamento_id
                 WHERE p.dia_id = ?
                 ORDER BY p.registrado_em DESC, p.numero DESC
                """, (rs, rowNum) -> {
                    PedidoModel pedido = pedidos.mapRow(rs, rowNum);
                    LancamentoModel venda = new LancamentoModel();
                    venda.setId(pedido.getLancamentoId());
                    venda.setDiaId(pedido.getDiaId());
                    venda.setValor(rs.getBigDecimal("venda_valor"));
                    String canal = rs.getString("venda_canal");
                    venda.setCanal(canal == null ? null : CanalVenda.valueOf(canal));
                    String forma = rs.getString("venda_forma_pagamento");
                    venda.setFormaPagamento(forma == null ? null : FormaPagamento.valueOf(forma));
                    venda.setValorRecebido(rs.getBigDecimal("venda_valor_recebido"));
                    venda.setTroco(rs.getBigDecimal("venda_troco"));
                    OffsetDateTime estornadoEm = rs.getObject("venda_estornado_em", OffsetDateTime.class);
                    venda.setEstornadoEm(estornadoEm == null
                            ? null
                            : estornadoEm.atZoneSameInstant(fuso).toOffsetDateTime());
                    return new PedidoComVenda(pedido, venda);
                }, diaId);
    }

    @Override
    public List<ItemPedidoModel> listarItensPorPedidos(List<Long> pedidoIds) {
        if (pedidoIds == null || pedidoIds.isEmpty()) {
            return List.of();
        }
        return jdbc.query("""
                SELECT id, pedido_id, posicao, item_cardapio_id, nome, preco_unitario, quantidade
                  FROM item_pedido
                 WHERE pedido_id = ANY(?)
                 ORDER BY pedido_id, posicao
                """, ps -> ps.setArray(1, ps.getConnection().createArrayOf("bigint", pedidoIds.toArray())),
                itemMapper());
    }

    private void carregarItens(PedidoModel pedido) {
        pedido.setItens(jdbc.query("""
                SELECT id, pedido_id, posicao, item_cardapio_id, nome, preco_unitario, quantidade
                  FROM item_pedido
                 WHERE pedido_id = ?
                 ORDER BY posicao
                """, itemMapper(), pedido.getId()));
    }

    private RowMapper<PedidoModel> pedidoMapper() {
        return (rs, rowNum) -> {
            PedidoModel m = new PedidoModel();
            m.setId(rs.getLong("id"));
            m.setDiaId(rs.getLong("dia_id"));
            m.setNumero(rs.getInt("numero"));
            m.setLancamentoId(rs.getLong("lancamento_id"));
            m.setCliente(rs.getString("cliente"));
            m.setTelefone(rs.getString("telefone"));
            m.setObservacao(rs.getString("observacao"));
            OffsetDateTime registradoEm = rs.getObject("registrado_em", OffsetDateTime.class);
            m.setRegistradoEm(registradoEm == null
                    ? null
                    : registradoEm.atZoneSameInstant(fuso).toOffsetDateTime());
            Timestamp criacao = rs.getTimestamp("data_hora_criacao");
            if (criacao != null) {
                m.setDataHoraCriacao(new java.util.Date(criacao.getTime()));
            }
            m.setAtivo(rs.getBoolean("ativo"));
            return m;
        };
    }

    private RowMapper<ItemPedidoModel> itemMapper() {
        return (rs, rowNum) -> {
            ItemPedidoModel m = new ItemPedidoModel();
            m.setId(rs.getLong("id"));
            m.setPedidoId(rs.getLong("pedido_id"));
            m.setPosicao(rs.getInt("posicao"));
            m.setItemCardapioId(rs.getLong("item_cardapio_id"));
            m.setNome(rs.getString("nome"));
            m.setPrecoUnitario(rs.getBigDecimal("preco_unitario"));
            m.setQuantidade(rs.getInt("quantidade"));
            return m;
        };
    }
}
