package br.com.beneditofogao.business.conta;

/** Corpo de {@code PUT /api/v1/minha-conta/senha}. Campo ausente ou nulo vale como vazio. */
public record TrocaSenhaRequest(String senhaAtual, String senhaNova, String confirmacao) {

    /** Sem as senhas, para nunca irem a um log. */
    @Override
    public String toString() {
        return "TrocaSenhaRequest[]";
    }
}
