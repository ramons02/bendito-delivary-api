package br.com.beneditofogao.business.sessao;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.stereotype.Component;

/**
 * Código da sessão e o resumo dele. O código vai só no cookie; o banco guarda só o
 * resumo, para que uma cópia do banco não sirva para entrar.
 */
@Component
public class GeradorToken {

    private static final int BYTES_DO_CODIGO = 32;

    private final SecureRandom aleatorio = new SecureRandom();

    /** 32 bytes aleatórios em Base64 para URL, sem preenchimento: 43 caracteres. */
    public String novoCodigo() {
        byte[] bytes = new byte[BYTES_DO_CODIGO];
        aleatorio.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** SHA-256 do código, em hexadecimal minúsculo: 64 caracteres. */
    public String resumo(String codigo) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha.digest(codigo.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível na plataforma.", e);
        }
    }
}
