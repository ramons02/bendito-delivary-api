package br.com.beneditofogao.business.conta;

/** Corpo de {@code POST /api/v1/contas}. Campo ausente ou nulo vale como vazio. */
public record NovaContaRequest(String usuario, String senha, String confirmacao) {

    /** Sem as senhas, para nunca irem a um log. */
    @Override
    public String toString() {
        return "NovaContaRequest[usuario=" + usuario + "]";
    }
}
