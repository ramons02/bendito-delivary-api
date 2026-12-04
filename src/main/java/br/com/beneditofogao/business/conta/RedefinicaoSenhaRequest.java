package br.com.beneditofogao.business.conta;

/** Corpo de {@code PUT /api/v1/contas/{id}/senha}. Campo ausente ou nulo vale como vazio. */
public record RedefinicaoSenhaRequest(String senha, String confirmacao) {

    /** Sem as senhas, para nunca irem a um log. */
    @Override
    public String toString() {
        return "RedefinicaoSenhaRequest[]";
    }
}
