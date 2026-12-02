package br.com.beneditofogao.business.lancamento;

import java.util.Arrays;
import java.util.Optional;

/**
 * De onde saiu o dinheiro da saída. Só a gaveta reduz o dinheiro em gaveta.
 */
public enum OrigemRecurso {

    GAVETA("Dinheiro da gaveta"),
    CONTA_PIX("Conta/PIX");

    private final String nome;

    OrigemRecurso(String nome) {
        this.nome = nome;
    }

    public String getNome() {
        return nome;
    }

    public static Optional<OrigemRecurso> de(String codigo) {
        return Arrays.stream(values())
                .filter(origem -> origem.name().equals(codigo))
                .findFirst();
    }
}
