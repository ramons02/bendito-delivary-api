package br.com.beneditofogao.business.sessao;

/** Corpo de {@code POST /api/v1/sessao}. Campo ausente ou nulo vale como vazio. */
public record EntradaRequest(String usuario, String senha) {
}
