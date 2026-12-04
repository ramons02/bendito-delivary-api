package br.com.beneditofogao.business.conta;

import br.com.beneditofogao.core.domains.BaseModel;

/**
 * Linha de {@code conta_admin}. O {@code ativo} herdado é a situação da conta: {@code true}
 * ativa, {@code false} desativada. O resumo BCrypt nunca sai em resposta nem em log.
 */
public class ContaModel extends BaseModel {

    private String usuario;
    private String senhaResumo;

    public String getUsuario() {
        return usuario;
    }

    public void setUsuario(String usuario) {
        this.usuario = usuario;
    }

    public String getSenhaResumo() {
        return senhaResumo;
    }

    public void setSenhaResumo(String senhaResumo) {
        this.senhaResumo = senhaResumo;
    }

    @Override
    public String toString() {
        return "ContaModel[id=" + getId() + "]";
    }
}
