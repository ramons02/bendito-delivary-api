package br.com.beneditofogao.business.conta;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ContaRepositoryImpl implements IContaRepository {

    private static final String COLUNAS = "id, usuario, senha_resumo, data_hora_criacao, ativo";

    private final JdbcTemplate jdbc;
    private final ZoneId fuso;

    public ContaRepositoryImpl(JdbcTemplate jdbc, @Value("${app.fuso:America/Sao_Paulo}") String fuso) {
        this.jdbc = jdbc;
        this.fuso = ZoneId.of(fuso);
    }

    @Override
    public long contar() {
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM conta_admin", Long.class);
        return total == null ? 0 : total;
    }

    @Override
    public Long inserir(ContaModel conta) {
        return jdbc.queryForObject("""
                INSERT INTO conta_admin (usuario, senha_resumo, data_hora_criacao, ativo)
                VALUES (?, ?, now(), ?)
                RETURNING id
                """, Long.class, conta.getUsuario(), conta.getSenhaResumo(), conta.isAtivo());
    }

    @Override
    public Optional<ContaModel> buscarPorUsuario(String usuario) {
        return jdbc.query("SELECT " + COLUNAS + " FROM conta_admin WHERE usuario = ?", ContaRepositoryImpl::conta,
                usuario).stream().findFirst();
    }

    @Override
    public Optional<ContaModel> buscarPorId(Long id) {
        return jdbc.query("SELECT " + COLUNAS + " FROM conta_admin WHERE id = ?", ContaRepositoryImpl::conta, id)
                .stream().findFirst();
    }

    @Override
    public List<SituacaoConta> travarTodas() {
        return jdbc.query("SELECT id, ativo FROM conta_admin ORDER BY id FOR UPDATE",
                (rs, n) -> new SituacaoConta(rs.getLong("id"), rs.getBoolean("ativo")));
    }

    @Override
    public List<ContaListada> listarComUltimoAcesso() {
        return jdbc.query("""
                SELECT c.id, c.usuario, c.ativo, MAX(s.iniciada_em) AS ultimo_acesso
                  FROM conta_admin c
                  LEFT JOIN sessao_admin s ON s.conta_id = c.id
                 GROUP BY c.id, c.usuario, c.ativo
                """, (rs, n) -> new ContaListada(rs.getLong("id"), rs.getString("usuario"), rs.getBoolean("ativo"),
                noFuso(rs.getObject("ultimo_acesso", OffsetDateTime.class))));
    }

    @Override
    public void atualizarSenha(Long id, String senhaResumo) {
        jdbc.update("UPDATE conta_admin SET senha_resumo = ? WHERE id = ?", senhaResumo, id);
    }

    @Override
    public void atualizarUsuario(Long id, String usuario) {
        jdbc.update("UPDATE conta_admin SET usuario = ? WHERE id = ?", usuario, id);
    }

    @Override
    public void atualizarSituacao(Long id, boolean ativa) {
        jdbc.update("UPDATE conta_admin SET ativo = ? WHERE id = ?", ativa, id);
    }

    private static ContaModel conta(ResultSet rs, int linha) throws SQLException {
        ContaModel conta = new ContaModel();
        conta.setId(rs.getLong("id"));
        conta.setUsuario(rs.getString("usuario"));
        conta.setSenhaResumo(rs.getString("senha_resumo"));
        Timestamp criacao = rs.getTimestamp("data_hora_criacao");
        if (criacao != null) {
            conta.setDataHoraCriacao(new java.util.Date(criacao.getTime()));
        }
        conta.setAtivo(rs.getBoolean("ativo"));
        return conta;
    }

    private OffsetDateTime noFuso(OffsetDateTime instante) {
        return instante == null ? null : instante.atZoneSameInstant(fuso).toOffsetDateTime();
    }
}
