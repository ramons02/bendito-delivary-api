package br.com.beneditofogao.business.marca;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class MarcaRepositoryImpl implements IMarcaRepository {

    private static final short ID = 1;

    private final JdbcTemplate jdbc;

    public MarcaRepositoryImpl(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public MarcaModel ler() {
        return jdbc.queryForObject("""
                SELECT nome, lema, whatsapp1, whatsapp2, instagram, cor,
                       CASE WHEN logo IS NULL THEN NULL ELSE logo_versao END AS logo_versao
                  FROM marca
                 WHERE id = ?
                """, MarcaRepositoryImpl::marca, ID);
    }

    @Override
    public Optional<LogoMarca> lerLogo() {
        return jdbc.query("SELECT logo, logo_tipo FROM marca WHERE id = ? AND logo IS NOT NULL",
                (rs, n) -> new LogoMarca(rs.getBytes("logo"), rs.getString("logo_tipo")), ID).stream().findFirst();
    }

    @Override
    public void salvar(MarcaModel marca, LogoMarca logo) {
        if (logo == null) {
            jdbc.update("""
                    UPDATE marca
                       SET nome = ?, lema = ?, whatsapp1 = ?, whatsapp2 = ?, instagram = ?, cor = ?
                     WHERE id = ?
                    """, marca.getNome(), marca.getLema(), marca.getWhatsapp1(), marca.getWhatsapp2(),
                    marca.getInstagram(), marca.getCor(), ID);
            return;
        }
        jdbc.update("""
                UPDATE marca
                   SET nome = ?, lema = ?, whatsapp1 = ?, whatsapp2 = ?, instagram = ?, cor = ?,
                       logo = ?, logo_tipo = ?, logo_versao = logo_versao + 1
                 WHERE id = ?
                """, marca.getNome(), marca.getLema(), marca.getWhatsapp1(), marca.getWhatsapp2(),
                marca.getInstagram(), marca.getCor(), logo.conteudo(), logo.tipo(), ID);
    }

    @Override
    public void restaurar() {
        jdbc.update("""
                UPDATE marca
                   SET nome = ?, lema = ?, whatsapp1 = ?, whatsapp2 = ?, instagram = ?, cor = ?,
                       logo = NULL, logo_tipo = NULL
                 WHERE id = ?
                """, MarcaPadrao.NOME, MarcaPadrao.LEMA, MarcaPadrao.WHATSAPP1, MarcaPadrao.WHATSAPP2,
                MarcaPadrao.INSTAGRAM, MarcaPadrao.COR, ID);
    }

    private static MarcaModel marca(ResultSet rs, int linha) throws SQLException {
        MarcaModel marca = new MarcaModel();
        marca.setId((long) ID);
        marca.setNome(rs.getString("nome"));
        marca.setLema(rs.getString("lema"));
        marca.setWhatsapp1(rs.getString("whatsapp1"));
        marca.setWhatsapp2(rs.getString("whatsapp2"));
        marca.setInstagram(rs.getString("instagram"));
        marca.setCor(rs.getString("cor"));
        int versao = rs.getInt("logo_versao");
        marca.setLogoVersao(rs.wasNull() ? null : versao);
        marca.setAtivo(true);
        return marca;
    }
}
