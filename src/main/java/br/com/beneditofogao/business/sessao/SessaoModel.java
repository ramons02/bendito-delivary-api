package br.com.beneditofogao.business.sessao;

import br.com.beneditofogao.core.domains.BaseModel;
import java.time.OffsetDateTime;

/**
 * Linha de {@code sessao_admin}. Válida enquanto não encerrada, antes de {@code expiraEm} e
 * com a conta de {@code contaId} ativa.
 */
public class SessaoModel extends BaseModel {

    private String tokenResumo;
    private Long contaId;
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

    /** Conta que abriu a sessão; nula só nas sessões anteriores à V15, que nunca valem. */
    public Long getContaId() {
        return contaId;
    }

    public void setContaId(Long contaId) {
        this.contaId = contaId;
    }

    /**
     * Na gravação, o usuário com que a conta entrou (registro histórico). Na leitura da sessão
     * válida, o usuário atual da conta.
     */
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
