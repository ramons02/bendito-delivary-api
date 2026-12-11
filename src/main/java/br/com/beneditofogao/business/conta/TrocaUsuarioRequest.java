package br.com.beneditofogao.business.conta;

/** Corpo de {@code PUT /api/v1/minha-conta/usuario}. Campo ausente ou nulo vale como vazio. */
public record TrocaUsuarioRequest(String senhaAtual, String usuario) {

    /** Sem as senhas, para nunca irem a um log. */
    @Override
    public String toString() {
        return "TrocaUsuarioRequest[usuario=" + usuario + "]";
    }
}
