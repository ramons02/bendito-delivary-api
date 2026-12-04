package br.com.beneditofogao.business.sessao;

import br.com.beneditofogao.core.domains.BaseModel;
import java.time.OffsetDateTime;

/** Linha de {@code sessao_admin}. Válida enquanto não encerrada e antes de {@code expiraEm}. */
public class SessaoModel extends BaseModel {

    private String tokenResumo;
    private String usuario;
    private OffsetDateTime iniciadaEm;
    private OffsetDateTime expiraEm;
    private OffsetDateTime encerradaEm;

    public String getTokenResumo() {
        return tokenResumo;
    }

    public void setTokenResumo(String tokenResumo) {
        this.tokenResumo = tokenResumo;
    }

    /** Usuário que abriu a sessão; nulo nas sessões anteriores à V14. */
    public String getUsuario() {
        return usuario;
    }

    public void setUsuario(String usuario) {
        this.usuario = usuario;
    }

    public OffsetDateTime getIniciadaEm() {
        return iniciadaEm;
    }

    public void setIniciadaEm(OffsetDateTime iniciadaEm) {
        this.iniciadaEm = iniciadaEm;
    }

    public OffsetDateTime getExpiraEm() {
        return expiraEm;
    }

    public void setExpiraEm(OffsetDateTime expiraEm) {
        this.expiraEm = expiraEm;
    }

    public OffsetDateTime getEncerradaEm() {
        return encerradaEm;
    }

    public void setEncerradaEm(OffsetDateTime encerradaEm) {
        this.encerradaEm = encerradaEm;
    }
}
