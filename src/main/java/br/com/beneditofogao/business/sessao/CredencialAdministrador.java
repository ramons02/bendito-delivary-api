package br.com.beneditofogao.business.sessao;

import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Usuário e resumo BCrypt da senha do único administrador, vindos do ambiente
 * ({@code ADMIN_USUARIO} e {@code ADMIN_SENHA_HASH}). Sem um dos dois, ou com o
 * resumo fora do formato, a API não inicia. As mensagens nunca repetem o valor.
 */
@Component
public class CredencialAdministrador {

    static final int USUARIO_MAXIMO = 60;
    private static final Pattern RESUMO_BCRYPT = Pattern.compile("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}");

    private final String usuario;
    private final String senhaResumo;

    public CredencialAdministrador(@Value("${admin.usuario:}") String usuario,
                                   @Value("${admin.senha-hash:}") String senhaResumo) {
        String aparado = usuario == null ? "" : usuario.strip();
        if (aparado.isEmpty()) {
            throw new IllegalStateException("A variável ADMIN_USUARIO não está configurada.");
        }
        if (aparado.length() > USUARIO_MAXIMO) {
            throw new IllegalStateException("A variável ADMIN_USUARIO precisa ter de 1 a 60 caracteres.");
        }
        if (senhaResumo == null || senhaResumo.isBlank()) {
            throw new IllegalStateException("A variável ADMIN_SENHA_HASH não está configurada.");
        }
        if (!RESUMO_BCRYPT.matcher(senhaResumo).matches()) {
            throw new IllegalStateException(
                    "A variável ADMIN_SENHA_HASH precisa ser um resumo BCrypt de 60 caracteres, começando por $2a$, $2b$ ou $2y$.");
        }
        this.usuario = aparado.toLowerCase(Locale.ROOT);
        this.senhaResumo = senhaResumo;
    }

    /** O usuário configurado, aparado e em minúsculas. */
    public String usuario() {
        return usuario;
    }

    public String senhaResumo() {
        return senhaResumo;
    }

    @Override
    public String toString() {
        return "CredencialAdministrador[usuario=" + usuario + "]";
    }
}
