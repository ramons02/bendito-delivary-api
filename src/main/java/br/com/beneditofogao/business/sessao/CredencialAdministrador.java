package br.com.beneditofogao.business.sessao;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Contas de administrador vindas do ambiente: a principal ({@code ADMIN_USUARIO} e
 * {@code ADMIN_SENHA_HASH}, obrigatórias) e as adicionais de {@code ADMIN_CONTAS_EXTRAS}
 * (opcional, {@code usuario:resumo} separadas por {@code ;}). Todas têm o mesmo acesso.
 * Com a principal ausente, ou com qualquer conta fora da regra, a API não inicia. As
 * mensagens nunca repetem o valor.
 */
@Component
public class CredencialAdministrador {

    static final int USUARIO_MAXIMO = 60;
    static final int EXTRAS_MAXIMO = 10;
    private static final Pattern RESUMO_BCRYPT = Pattern.compile("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}");

    /** Uma conta: usuário aparado e em minúsculas e o resumo BCrypt da senha. */
    public record Conta(String usuario, String senhaResumo) {
        @Override
        public String toString() {
            return "Conta[usuario=" + usuario + "]";
        }
    }

    private final List<Conta> contas;

    public CredencialAdministrador(String usuario, String senhaResumo) {
        this(usuario, senhaResumo, "");
    }

    @Autowired
    public CredencialAdministrador(@Value("${admin.usuario:}") String usuario,
                                   @Value("${admin.senha-hash:}") String senhaResumo,
                                   @Value("${admin.contas-extras:}") String extras) {
        List<Conta> lista = new ArrayList<>();
        lista.add(new Conta(usuarioValido(usuario, "ADMIN_USUARIO", "A variável ADMIN_USUARIO"),
                resumoValido(senhaResumo, "ADMIN_SENHA_HASH", "A variável ADMIN_SENHA_HASH")));
        lista.addAll(extras(extras));
        Set<String> vistos = new HashSet<>();
        for (Conta conta : lista) {
            if (!vistos.add(conta.usuario())) {
                throw new IllegalStateException(
                        "As variáveis ADMIN_USUARIO e ADMIN_CONTAS_EXTRAS repetem o mesmo usuário.");
            }
        }
        this.contas = List.copyOf(lista);
    }

    private static List<Conta> extras(String extras) {
        if (extras == null || extras.isBlank()) {
            return List.of();
        }
        String[] partes = extras.split(";", -1);
        if (partes.length > EXTRAS_MAXIMO) {
            throw new IllegalStateException(
                    "A variável ADMIN_CONTAS_EXTRAS aceita no máximo " + EXTRAS_MAXIMO + " contas.");
        }
        List<Conta> lista = new ArrayList<>();
        for (int i = 0; i < partes.length; i++) {
            String parte = partes[i].strip();
            String posicao = "A conta " + (i + 1) + " de ADMIN_CONTAS_EXTRAS";
            int separador = parte.indexOf(':');
            if (separador < 0) {
                throw new IllegalStateException(posicao + " precisa estar no formato usuario:resumo.");
            }
            lista.add(new Conta(usuarioValido(parte.substring(0, separador), null, posicao),
                    resumoValido(parte.substring(separador + 1).strip(), null, posicao)));
        }
        return lista;
    }

    private static String usuarioValido(String usuario, String variavel, String origem) {
        String aparado = usuario == null ? "" : usuario.strip();
        if (aparado.isEmpty()) {
            throw new IllegalStateException(variavel != null
                    ? "A variável " + variavel + " não está configurada."
                    : origem + " está sem usuário.");
        }
        if (aparado.length() > USUARIO_MAXIMO) {
            throw new IllegalStateException(variavel != null
                    ? "A variável " + variavel + " precisa ter de 1 a 60 caracteres."
                    : origem + " precisa ter usuário de 1 a 60 caracteres.");
        }
        return aparado.toLowerCase(Locale.ROOT);
    }

    private static String resumoValido(String resumo, String variavel, String origem) {
        if (resumo == null || resumo.isBlank()) {
            throw new IllegalStateException(variavel != null
                    ? "A variável " + variavel + " não está configurada."
                    : origem + " está sem resumo da senha.");
        }
        if (!RESUMO_BCRYPT.matcher(resumo).matches()) {
            throw new IllegalStateException((variavel != null ? origem + " precisa ser" : origem + " precisa ter")
                    + " um resumo BCrypt de 60 caracteres, começando por $2a$, $2b$ ou $2y$.");
        }
        return resumo;
    }

    /** O usuário da conta principal, aparado e em minúsculas. */
    public String usuario() {
        return contas.get(0).usuario();
    }

    /** O resumo da conta principal. */
    public String senhaResumo() {
        return contas.get(0).senhaResumo();
    }

    public List<Conta> contas() {
        return contas;
    }

    /**
     * A conta do usuário já aparado e em minúsculas. Compara com todas as contas, sem parar
     * na primeira, para o tempo não depender de qual conta confere.
     */
    public Optional<Conta> buscar(String usuario) {
        byte[] digitado = usuario.getBytes(StandardCharsets.UTF_8);
        Conta achada = null;
        for (Conta conta : contas) {
            if (MessageDigest.isEqual(digitado, conta.usuario().getBytes(StandardCharsets.UTF_8))) {
                achada = conta;
            }
        }
        return Optional.ofNullable(achada);
    }

    @Override
    public String toString() {
        return "CredencialAdministrador[usuarios=" + contas.stream().map(Conta::usuario).toList() + "]";
    }
}
