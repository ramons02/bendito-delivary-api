package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.repositories.AbstractRepository;
import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository("businessDiaRepository")
public class DiaRepositoryImpl extends AbstractRepository<DiaModel> implements IDiaRepository {

    public DiaRepositoryImpl(JdbcTemplate jdbc) {
        super(jdbc);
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
            m.setAtivo(rs.getBoolean("ativo"));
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
    public long contarLancamentos(Long diaId) {
        Long total = jdbc.queryForObject(
                "SELECT COUNT(*) FROM lancamento WHERE dia_id = ? AND ativo = true", Long.class, diaId);
        return total == null ? 0L : total;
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
