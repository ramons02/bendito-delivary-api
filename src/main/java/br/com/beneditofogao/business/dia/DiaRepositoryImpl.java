package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.repositories.AbstractRepository;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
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

@Repository("businessDiaRepository")
public class DiaRepositoryImpl extends AbstractRepository<DiaModel> implements IDiaRepository {

    private final ZoneId fuso;

    public DiaRepositoryImpl(JdbcTemplate jdbc,
                             @Value("${app.fuso:America/Sao_Paulo}") String fuso) {
        super(jdbc);
        this.fuso = ZoneId.of(fuso);
    }

    @Override
    protected String getTableName() {
        return "dia";
    }

    @Override
    protected RowMapper<DiaModel> getRowMapper() {
        return (rs, rowNum) -> {
            DiaModel m = new DiaModel();
            m.setId(rs.getLong("id"));
            m.setDataInicio(rs.getObject("data_inicio", LocalDate.class));
            m.setHoraInicio(rs.getObject("hora_inicio", LocalTime.class));
            m.setEstado(EstadoDia.valueOf(rs.getString("estado")));
            OffsetDateTime encerrado = rs.getObject("encerrado_em", OffsetDateTime.class);
            m.setEncerradoEm(encerrado == null ? null : encerrado.atZoneSameInstant(fuso).toOffsetDateTime());
            m.setAtivo(rs.getBoolean("ativo"));
            m.setTrocoInicial(rs.getBigDecimal("troco_inicial"));
            m.setValorEsperado(rs.getBigDecimal("valor_esperado"));
            m.setValorContado(rs.getBigDecimal("valor_contado"));
            m.setDiferenca(rs.getBigDecimal("diferenca"));
            Timestamp criacao = rs.getTimestamp("data_hora_criacao");
            if (criacao != null) {
                m.setDataHoraCriacao(new java.util.Date(criacao.getTime()));
            }
            return m;
        };
    }

    @Override
    public Optional<DiaModel> buscarEmAndamento() {
        List<DiaModel> result = jdbc.query(
                getSelectSql() + " WHERE estado = 'EM_ANDAMENTO' AND ativo = true ORDER BY id LIMIT 1",
                getRowMapper());
        return result.isEmpty() ? Optional.empty() : Optional.of(result.get(0));
    }

    @Override
    public Optional<DiaModel> buscarEmAndamentoParaAtualizacao() {
        List<DiaModel> result = jdbc.query(
                getSelectSql() + " WHERE estado = 'EM_ANDAMENTO' AND ativo = true"
                        + " ORDER BY id LIMIT 1 FOR UPDATE",
                getRowMapper());
        return result.isEmpty() ? Optional.empty() : Optional.of(result.get(0));
    }

    @Override
    public void encerrar(DiaModel dia) {
        jdbc.update("UPDATE dia SET estado = 'ENCERRADO', encerrado_em = ?,"
                        + " troco_inicial = ?, valor_esperado = ?, valor_contado = ?, diferenca = ?"
                        + " WHERE id = ? AND estado = 'EM_ANDAMENTO'",
                dia.getEncerradoEm(), dia.getTrocoInicial(), dia.getValorEsperado(),
                dia.getValorContado(), dia.getDiferenca(), dia.getId());
    }

    @Override
    public DiaModel inserirNovoDia(DiaModel dia) {
        return salvar(dia);
    }

    @Override
    public boolean existeLancamento(Long diaId) {
        Boolean existe = jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM lancamento WHERE dia_id = ? AND ativo = true)",
                Boolean.class, diaId);
        return Boolean.TRUE.equals(existe);
    }

    @Override
    public DiaResumo resumo(Long diaId) {
        return jdbc.queryForObject("""
                        SELECT COUNT(*) AS total_lancamentos,
                               COALESCE(SUM(valor) FILTER (WHERE %s), 0) AS total_entradas,
                               COALESCE(SUM(valor) FILTER (WHERE %s), 0) AS total_despesas,
                               COALESCE(SUM(valor) FILTER (WHERE %s), 0) AS total_sangrias
                        FROM lancamento
                        WHERE dia_id = ? AND ativo = true
                        """.formatted(FiltrosLancamento.VENDA, FiltrosLancamento.DESPESA,
                        FiltrosLancamento.SANGRIA),
                (rs, rowNum) -> {
                    BigDecimal entradas = rs.getBigDecimal("total_entradas");
                    BigDecimal despesas = rs.getBigDecimal("total_despesas");
                    // A sangria não é despesa e não entra no resultado (Art. VIII).
                    // O estornado não entra em nenhuma soma, só na contagem.
                    BigDecimal sangrias = rs.getBigDecimal("total_sangrias");
                    return new DiaResumo(rs.getLong("total_lancamentos"), entradas, despesas,
                            sangrias, entradas.subtract(despesas));
                }, diaId);
    }

    /**
     * Consulta do histórico (HU-002 estendida pela HU-009). Filtra pela data de início,
     * cada ponta só quando informada. As somas por dia seguem o Artigo VIII e excluem
     * o estornado (HU-007); a contagem inclui todos. A diferença vem da coluna
     * {@code diferenca} gravada no fechamento (HU-008), lida pelo mapeador do dia,
     * nula quando o dia não tem valor contado.
     */
    @Override
    public List<DiaComResumo> listarEncerradosComResumo(PeriodoFiltro filtro) {
        StringBuilder condicoes = new StringBuilder("d.estado = 'ENCERRADO' AND d.ativo = true");
        List<Object> parametros = new ArrayList<>();
        if (filtro.dataInicial() != null) {
            condicoes.append(" AND d.data_inicio >= ?");
            parametros.add(Date.valueOf(filtro.dataInicial()));
        }
        if (filtro.dataFinal() != null) {
            condicoes.append(" AND d.data_inicio <= ?");
            parametros.add(Date.valueOf(filtro.dataFinal()));
        }
        String sql = """
                SELECT d.*,
                       (SELECT COUNT(*) FROM lancamento l
                         WHERE l.dia_id = d.id AND l.ativo = true) AS total_lancamentos,
                       COALESCE((SELECT SUM(l.valor) FROM lancamento l
                         WHERE l.dia_id = d.id AND l.ativo = true AND %s), 0) AS total_entradas,
                       COALESCE((SELECT SUM(l.valor) FROM lancamento l
                         WHERE l.dia_id = d.id AND l.ativo = true AND %s), 0) AS total_despesas,
                       COALESCE((SELECT SUM(l.valor) FROM lancamento l
                         WHERE l.dia_id = d.id AND l.ativo = true AND %s), 0) AS total_sangrias
                FROM dia d
                WHERE %s
                ORDER BY d.encerrado_em DESC, d.id DESC
                """.formatted(FiltrosLancamento.VENDA, FiltrosLancamento.DESPESA,
                FiltrosLancamento.SANGRIA, condicoes);
        return jdbc.query(sql, (rs, rowNum) -> {
            DiaModel dia = getRowMapper().mapRow(rs, rowNum);
            BigDecimal entradas = rs.getBigDecimal("total_entradas");
            BigDecimal despesas = rs.getBigDecimal("total_despesas");
            // A sangria não é despesa e não entra no resultado (Art. VIII).
            BigDecimal sangrias = rs.getBigDecimal("total_sangrias");
            DiaResumo resumo = new DiaResumo(rs.getLong("total_lancamentos"), entradas, despesas,
                    sangrias, entradas.subtract(despesas));
            return new DiaComResumo(dia, resumo);
        }, parametros.toArray());
    }

    @Override
    public boolean existeDiaEncerrado() {
        Boolean existe = jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM dia WHERE estado = 'ENCERRADO' AND ativo = true)",
                Boolean.class);
        return Boolean.TRUE.equals(existe);
    }

    @Override
    public DiaModel salvar(DiaModel dia) {
        String sql = "INSERT INTO dia (data_inicio, hora_inicio, estado, data_hora_criacao, ativo) "
                + "VALUES (?, ?, ?, ?, true)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var ps = connection.prepareStatement(sql, new String[] {"id"});
            ps.setDate(1, Date.valueOf(dia.getDataInicio()));
            ps.setTime(2, Time.valueOf(dia.getHoraInicio()));
            ps.setString(3, dia.getEstado().name());
            ps.setTimestamp(4, Timestamp.valueOf(LocalDateTime.now()));
            return ps;
        }, keyHolder);
        dia.setId(keyHolder.getKey().longValue());
        dia.setAtivo(true);
        return dia;
    }

    @Override
    public void atualizar(DiaModel dia) {
        jdbc.update("UPDATE dia SET data_inicio = ?, hora_inicio = ?, estado = ? WHERE id = ?",
                Date.valueOf(dia.getDataInicio()), Time.valueOf(dia.getHoraInicio()),
                dia.getEstado().name(), dia.getId());
    }
}
