package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.core.repositories.AbstractRepository;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository("businessLancamentoRepository")
public class LancamentoRepositoryImpl extends AbstractRepository<LancamentoModel>
        implements ILancamentoRepository {

    private final ZoneId fuso;

    public LancamentoRepositoryImpl(JdbcTemplate jdbc,
                                    @Value("${app.fuso:America/Sao_Paulo}") String fuso) {
        super(jdbc);
        this.fuso = ZoneId.of(fuso);
    }

    @Override
    protected String getTableName() {
        return "lancamento";
    }

    @Override
    protected RowMapper<LancamentoModel> getRowMapper() {
        return (rs, rowNum) -> {
            LancamentoModel m = new LancamentoModel();
            m.setId(rs.getLong("id"));
            m.setDiaId(rs.getLong("dia_id"));
            m.setTipo(LancamentoTipo.valueOf(rs.getString("tipo")));
            m.setValor(rs.getBigDecimal("valor"));

            String canal = rs.getString("canal");
            m.setCanal(canal == null ? null : CanalVenda.valueOf(canal));

            String formaPagamento = rs.getString("forma_pagamento");
            m.setFormaPagamento(formaPagamento == null ? null : FormaPagamento.valueOf(formaPagamento));

            m.setValorRecebido(rs.getBigDecimal("valor_recebido"));
            m.setTroco(rs.getBigDecimal("troco"));
            String categoria = rs.getString("categoria");
            m.setCategoria(categoria == null ? null : CategoriaSaida.valueOf(categoria));

            String origemRecurso = rs.getString("origem_recurso");
            m.setOrigemRecurso(origemRecurso == null ? null : OrigemRecurso.valueOf(origemRecurso));

            m.setDescricao(rs.getString("descricao"));
            m.setOrigem(OrigemLancamento.valueOf(rs.getString("origem")));

            OffsetDateTime registradoEm = rs.getObject("registrado_em", OffsetDateTime.class);
            m.setRegistradoEm(registradoEm == null
                    ? null
                    : registradoEm.atZoneSameInstant(fuso).toOffsetDateTime());

            OffsetDateTime estornadoEm = rs.getObject("estornado_em", OffsetDateTime.class);
            m.setEstornadoEm(estornadoEm == null
                    ? null
                    : estornadoEm.atZoneSameInstant(fuso).toOffsetDateTime());

            m.setAtivo(rs.getBoolean("ativo"));
            Timestamp criacao = rs.getTimestamp("data_hora_criacao");
            if (criacao != null) {
                m.setDataHoraCriacao(new java.util.Date(criacao.getTime()));
            }
            return m;
        };
    }

    @Override
    public LancamentoModel inserir(LancamentoModel lancamento) {
        String sql = """
                INSERT INTO lancamento
                    (dia_id, tipo, valor, canal, forma_pagamento, descricao, origem,
                     registrado_em, data_hora_criacao, valor_recebido, troco,
                     categoria, origem_recurso, ativo)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, true)
                """;
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var ps = connection.prepareStatement(sql, new String[] {"id"});
            ps.setLong(1, lancamento.getDiaId());
            ps.setString(2, lancamento.getTipo().name());
            ps.setBigDecimal(3, lancamento.getValor());
            if (lancamento.getCanal() == null) {
                ps.setNull(4, Types.VARCHAR);
            } else {
                ps.setString(4, lancamento.getCanal().name());
            }
            if (lancamento.getFormaPagamento() == null) {
                ps.setNull(5, Types.VARCHAR);
            } else {
                ps.setString(5, lancamento.getFormaPagamento().name());
            }
            if (lancamento.getDescricao() == null) {
                ps.setNull(6, Types.VARCHAR);
            } else {
                ps.setString(6, lancamento.getDescricao());
            }
            ps.setString(7, lancamento.getOrigem().name());
            ps.setObject(8, lancamento.getRegistradoEm());
            ps.setTimestamp(9, Timestamp.valueOf(LocalDateTime.now()));
            ps.setBigDecimal(10, lancamento.getValorRecebido());
            ps.setBigDecimal(11, lancamento.getTroco());
            if (lancamento.getCategoria() == null) {
                ps.setNull(12, Types.VARCHAR);
            } else {
                ps.setString(12, lancamento.getCategoria().name());
            }
            if (lancamento.getOrigemRecurso() == null) {
                ps.setNull(13, Types.VARCHAR);
            } else {
                ps.setString(13, lancamento.getOrigemRecurso().name());
            }
            return ps;
        }, keyHolder);
        lancamento.setId(keyHolder.getKey().longValue());
        lancamento.setAtivo(true);
        return lancamento;
    }

    /**
     * Todas as movimentações do dia, inclusive as estornadas, da mais recente para
     * a mais antiga, com o id decrescente desempatando o mesmo instante.
     */
    @Override
    public List<LancamentoModel> listarPorDia(Long diaId) {
        return jdbc.query("""
                SELECT id, dia_id, tipo, valor, canal, forma_pagamento, valor_recebido, troco,
                       categoria, origem_recurso, descricao, origem, registrado_em, estornado_em,
                       ativo, data_hora_criacao
                  FROM lancamento
                 WHERE dia_id = ?
                 ORDER BY registrado_em DESC, id DESC
                """, getRowMapper(), diaId);
    }

    @Override
    public Optional<LancamentoModel> buscarPorIdNoDia(Long id, Long diaId) {
        return jdbc.query("""
                SELECT id, dia_id, tipo, valor, canal, forma_pagamento, valor_recebido, troco,
                       categoria, origem_recurso, descricao, origem, registrado_em, estornado_em,
                       ativo, data_hora_criacao
                  FROM lancamento
                 WHERE id = ? AND dia_id = ?
                """, getRowMapper(), id, diaId).stream().findFirst();
    }

    /** Só a coluna do estorno muda. Nenhum lançamento é excluído. */
    @Override
    public int marcarEstornado(Long id, Long diaId, OffsetDateTime instante) {
        return jdbc.update("""
                UPDATE lancamento SET estornado_em = ?
                 WHERE id = ? AND dia_id = ? AND estornado_em IS NULL
                """, instante, id, diaId);
    }

    @Override
    public LancamentoModel salvar(LancamentoModel lancamento) {
        return inserir(lancamento);
    }

    @Override
    public void atualizar(LancamentoModel lancamento) {
        throw new UnsupportedOperationException("Lançamento não pode ser alterado.");
    }
}
