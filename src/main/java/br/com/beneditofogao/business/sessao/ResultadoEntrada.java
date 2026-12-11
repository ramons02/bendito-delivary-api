package br.com.beneditofogao.business.sessao;

/**
 * Resultado de uma tentativa de entrada, entre o serviço e o controlador. O código
 * da sessão aberta só sai no {@code Set-Cookie}.
 */
public sealed interface ResultadoEntrada {

    /** Sessão aberta, com o código que vai no cookie. */
    record Aberta(SessaoDTO sessao, String codigo) implements ResultadoEntrada {
    }

    /** Login bloqueado, com os segundos que faltam para o fim do bloqueio. */
    record Bloqueada(long segundosRestantesBloqueio) implements ResultadoEntrada {
    }

    /** Usuário ou senha não confere. */
    record Recusada() implements ResultadoEntrada {
    }
}
