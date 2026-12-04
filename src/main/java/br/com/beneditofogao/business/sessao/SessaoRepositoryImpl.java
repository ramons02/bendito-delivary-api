package br.com.beneditofogao.business.sessao;

import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class SessaoRepositoryImpl implements ISessaoRepository {

    private final JdbcTemplate jdbc;
    private final ZoneId fuso;

    public SessaoRepositoryImpl(JdbcTemplate jdbc, @Value("${app.fuso:America/Sao_Paulo}") String fuso) {
        this.jdbc = jdbc;
        this.fuso = ZoneId.of(fuso);
    }

    @Override
    public Long inserir(SessaoModel sessao) {
        return jdbc.queryForObject("""
                INSERT INTO sessao_admin (token_resumo, conta_id, usuario, iniciada_em, expira_em,
                                          data_hora_criacao, ativo)
                VALUES (?, ?, ?, ?, ?, now(), true)
                RETURNING id
                """, Long.class, sessao.getTokenResumo(), sessao.getContaId(), sessao.getUsuario(),
                sessao.getIniciadaEm(), sessao.getExpiraEm());
    }

    @Override
    public Optional<SessaoModel> buscarValidaPorResumo(String resumo, OffsetDateTime agora) {
        return jdbc.query("""
                SELECT s.id, s.token_resumo, s.conta_id, c.usuario, s.iniciada_em, s.expira_em, s.encerrada_em,
                       s.data_hora_criacao, s.ativo
                  FROM sessao_admin s
                  JOIN conta_admin c ON c.id = s.conta_id AND c.ativo
                 WHERE s.token_resumo = ?
                   AND s.encerrada_em IS NULL
                   AND s.expira_em > ?
                """, mapeador(), resumo, agora).stream().findFirst();
    }

    @Override
    public int encerrar(String resumo, OffsetDateTime agora) {
        return jdbc.update("""
                UPDATE sessao_admin
                   SET encerrada_em = ?
                 WHERE token_resumo = ?
                   AND encerrada_em IS NULL
                   AND expira_em > ?
                """, agora, resumo, agora);
    }

    @Override
    public int encerrarDaConta(Long contaId, OffsetDateTime agora) {
        return jdbc.update("""
                UPDATE sessao_admin
                   SET encerrada_em = ?
                 WHERE conta_id = ?
                   AND encerrada_em IS NULL
                """, agora, contaId);
    }

    @Override
    public int encerrarOutrasDaConta(Long contaId, Long sessaoId, OffsetDateTime agora) {
        return jdbc.update("""
                UPDATE sessao_admin
                   SET encerrada_em = ?
                 WHERE conta_id = ?
                   AND id <> ?
                   AND encerrada_em IS NULL
                """, agora, contaId, sessaoId);
    }

    private RowMapper<SessaoModel> mapeador() {
        return (rs, n) -> {
            SessaoModel m = new SessaoModel();
            m.setId(rs.getLong("id"));
            m.setTokenResumo(rs.getString("token_resumo"));
            long contaId = rs.getLong("conta_id");
            m.setContaId(rs.wasNull() ? null : contaId);
            m.setUsuario(rs.getString("usuario"));
            m.setIniciadaEm(noFuso(rs.getObject("iniciada_em", OffsetDateTime.class)));
            m.setExpiraEm(noFuso(rs.getObject("expira_em", OffsetDateTime.class)));
            m.setEncerradaEm(noFuso(rs.getObject("encerrada_em", OffsetDateTime.class)));
            Timestamp criacao = rs.getTimestamp("data_hora_criacao");
            if (criacao != null) {
                m.setDataHoraCriacao(new java.util.Date(criacao.getTime()));
            }
            m.setAtivo(rs.getBoolean("ativo"));
            return m;
        };
    }

    private OffsetDateTime noFuso(OffsetDateTime instante) {
        return instante == null ? null : instante.atZoneSameInstant(fuso).toOffsetDateTime();
    }
}
