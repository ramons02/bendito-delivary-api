package br.com.beneditofogao.business.sessao;

/** Sessão devolvida na entrada e na confirmação: o usuário configurado e os segundos até vencer. */
public record SessaoDTO(String usuario, long segundosRestantes) {
}
