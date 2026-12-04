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
                INSERT INTO sessao_admin (token_resumo, usuario, iniciada_em, expira_em, data_hora_criacao, ativo)
                VALUES (?, ?, ?, ?, now(), true)
                RETURNING id
                """, Long.class, sessao.getTokenResumo(), sessao.getUsuario(), sessao.getIniciadaEm(), sessao.getExpiraEm());
    }

    @Override
    public Optional<SessaoModel> buscarValidaPorResumo(String resumo, OffsetDateTime agora) {
        return jdbc.query("""
                SELECT id, token_resumo, usuario, iniciada_em, expira_em, encerrada_em, data_hora_criacao, ativo
                  FROM sessao_admin
                 WHERE token_resumo = ?
                   AND encerrada_em IS NULL
                   AND expira_em > ?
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

    private RowMapper<SessaoModel> mapeador() {
        return (rs, n) -> {
            SessaoModel m = new SessaoModel();
            m.setId(rs.getLong("id"));
            m.setTokenResumo(rs.getString("token_resumo"));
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
