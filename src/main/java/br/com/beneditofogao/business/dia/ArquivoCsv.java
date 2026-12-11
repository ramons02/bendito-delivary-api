package br.com.beneditofogao.business.dia;

import java.util.Arrays;
import java.util.Objects;

/**
 * Arquivo CSV pronto para download (HU-011): o nome sugerido e os bytes em UTF-8,
 * já com a marca de ordem de bytes no início.
 */
public record ArquivoCsv(String nome, byte[] conteudo) {

    public ArquivoCsv {
        Objects.requireNonNull(nome, "nome");
        conteudo = conteudo.clone();
    }

    @Override
    public byte[] conteudo() {
        return conteudo.clone();
    }

    @Override
    public boolean equals(Object outro) {
        return outro instanceof ArquivoCsv arquivo
                && nome.equals(arquivo.nome)
                && Arrays.equals(conteudo, arquivo.conteudo);
    }

    @Override
    public int hashCode() {
        return 31 * nome.hashCode() + Arrays.hashCode(conteudo);
    }

    @Override
    public String toString() {
        return "ArquivoCsv[nome=" + nome + ", bytes=" + conteudo.length + "]";
    }
}
