package br.com.beneditofogao.business.marca;

import java.util.Arrays;
import java.util.Optional;

/**
 * Tipos aceitos para a logo, reconhecidos pela assinatura dos primeiros bytes e nunca pela
 * extensão do arquivo (pesquisa, item 11): PNG {@code 89 50 4E 47 0D 0A 1A 0A}, JPEG
 * {@code FF D8 FF} e WebP {@code RIFF} nos bytes 0 a 3 e {@code WEBP} nos bytes 8 a 11.
 */
public enum TipoImagem {

    PNG("image/png"),
    JPEG("image/jpeg"),
    WEBP("image/webp");

    private static final byte[] ASSINATURA_PNG = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] ASSINATURA_JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] RIFF = {'R', 'I', 'F', 'F'};
    private static final byte[] WEBP_MARCA = {'W', 'E', 'B', 'P'};

    private final String tipoConteudo;

    TipoImagem(String tipoConteudo) {
        this.tipoConteudo = tipoConteudo;
    }

    /** Tipo de conteúdo gravado em {@code marca.logo_tipo} e devolvido na rota da logo. */
    public String tipoConteudo() {
        return tipoConteudo;
    }

    /** O tipo pela assinatura, ou vazio quando os bytes não começam como PNG, JPEG nem WebP. */
    public static Optional<TipoImagem> detectar(byte[] conteudo) {
        if (conteudo == null) {
            return Optional.empty();
        }
        if (comeca(conteudo, 0, ASSINATURA_PNG)) {
            return Optional.of(PNG);
        }
        if (comeca(conteudo, 0, ASSINATURA_JPEG)) {
            return Optional.of(JPEG);
        }
        if (comeca(conteudo, 0, RIFF) && comeca(conteudo, 8, WEBP_MARCA)) {
            return Optional.of(WEBP);
        }
        return Optional.empty();
    }

    private static boolean comeca(byte[] conteudo, int inicio, byte[] assinatura) {
        int fim = inicio + assinatura.length;
        return conteudo.length >= fim && Arrays.equals(conteudo, inicio, fim, assinatura, 0, assinatura.length);
    }
}
