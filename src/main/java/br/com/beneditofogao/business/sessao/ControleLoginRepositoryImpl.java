package br.com.beneditofogao.business.sessao;

import java.time.OffsetDateTime;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ControleLoginRepositoryImpl implements IControleLoginRepository {

    private final JdbcTemplate jdbc;

    public ControleLoginRepositoryImpl(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public ControleLogin travar() {
        return jdbc.queryForObject(
                "SELECT falhas_seguidas, bloqueado_ate FROM controle_login WHERE id = 1 FOR UPDATE",
                (rs, n) -> new ControleLogin(rs.getInt("falhas_seguidas"),
                        rs.getObject("bloqueado_ate", OffsetDateTime.class)));
    }

    @Override
    public void atualizar(int falhasSeguidas, OffsetDateTime bloqueadoAte) {
        jdbc.update("UPDATE controle_login SET falhas_seguidas = ?, bloqueado_ate = ? WHERE id = 1",
                falhasSeguidas, bloqueadoAte);
    }
}
