package br.com.beneditofogao.business.marca;

import java.util.Arrays;
import java.util.Objects;

/**
 * Imagem da logo própria: os bytes e o tipo de conteúdo ({@code image/png}, {@code image/jpeg}
 * ou {@code image/webp}), entre a validação, o repositório e o controlador.
 */
public record LogoMarca(byte[] conteudo, String tipo) {

    @Override
    public boolean equals(Object outro) {
        return outro instanceof LogoMarca logo && Arrays.equals(conteudo, logo.conteudo)
                && Objects.equals(tipo, logo.tipo);
    }

    @Override
    public int hashCode() {
        return 31 * Arrays.hashCode(conteudo) + Objects.hashCode(tipo);
    }

    /** Só o tipo e o tamanho, para a imagem nunca ir a um log. */
    @Override
    public String toString() {
        return "LogoMarca[tipo=" + tipo + ", bytes=" + (conteudo == null ? 0 : conteudo.length) + "]";
    }
}
