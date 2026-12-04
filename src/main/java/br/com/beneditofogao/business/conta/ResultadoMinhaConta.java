package br.com.beneditofogao.business.conta;

/**
 * Resultado de uma troca em Minha conta, entre o serviço e o controlador. Do bloqueio em diante
 * o serviço não lança exceção, para a transação gravar a contagem das tentativas e a zeragem
 * mesmo quando a resposta é recusa.
 */
public sealed interface ResultadoMinhaConta {

    /** Troca feita, com o usuário da conta depois dela. */
    record Feita(String usuario) implements ResultadoMinhaConta {
    }

    /** Login bloqueado, com os segundos que faltam para o fim do bloqueio. */
    record Bloqueada(long segundos) implements ResultadoMinhaConta {
    }

    /** Recusa de um campo, com o nome do campo e a mensagem fixa. */
    record Recusada(String campo, String mensagem) implements ResultadoMinhaConta {
    }
}
