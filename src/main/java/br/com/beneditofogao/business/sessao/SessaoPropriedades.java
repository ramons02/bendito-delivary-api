package br.com.beneditofogao.business.sessao;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Parâmetros da sessão e do bloqueio, lidos do ambiente na subida. Valor fora da
 * regra impede a API de iniciar, com uma mensagem que diz a variável sem repetir
 * o valor recebido.
 */
@Component
public class SessaoPropriedades {

    private final int duracaoHoras;
    private final int maxTentativas;
    private final int bloqueioSegundos;
    private final boolean cookieSeguro;

    public SessaoPropriedades(@Value("${sessao.horas:8}") String duracaoHoras,
                              @Value("${login.max-tentativas:5}") String maxTentativas,
                              @Value("${login.bloqueio-segundos:30}") String bloqueioSegundos,
                              @Value("${sessao.cookie-seguro:true}") String cookieSeguro) {
        this.duracaoHoras = inteiro(duracaoHoras, "SESSAO_HORAS", 8, 1, 24);
        this.maxTentativas = inteiro(maxTentativas, "LOGIN_MAX_TENTATIVAS", 5, 1, 20);
        this.bloqueioSegundos = inteiro(bloqueioSegundos, "LOGIN_BLOQUEIO_SEGUNDOS", 30, 1, 3600);
        this.cookieSeguro = logico(cookieSeguro);
    }

    public int duracaoHoras() {
        return duracaoHoras;
    }

    public int maxTentativas() {
        return maxTentativas;
    }

    public int bloqueioSegundos() {
        return bloqueioSegundos;
    }

    public boolean cookieSeguro() {
        return cookieSeguro;
    }

    private static int inteiro(String valor, String variavel, int padrao, int minimo, int maximo) {
        if (valor == null || valor.isBlank()) {
            return padrao;
        }
        int numero;
        try {
            numero = Integer.parseInt(valor.strip());
        } catch (NumberFormatException e) {
            throw foraDaRegra(variavel, minimo, maximo);
        }
        if (numero < minimo || numero > maximo) {
            throw foraDaRegra(variavel, minimo, maximo);
        }
        return numero;
    }

    private static IllegalStateException foraDaRegra(String variavel, int minimo, int maximo) {
        return new IllegalStateException("A variável " + variavel + " precisa ser um número inteiro de "
                + minimo + " a " + maximo + ".");
    }

    private static boolean logico(String valor) {
        if (valor == null || valor.isBlank()) {
            return true;
        }
        return switch (valor.strip().toLowerCase(java.util.Locale.ROOT)) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalStateException("A variável SESSAO_COOKIE_SEGURO precisa ser true ou false.");
        };
    }
}
