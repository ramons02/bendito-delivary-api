package br.com.beneditofogao.business.conta;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Regras de campo das contas. Os tamanhos contam pontos de código (um acento ou um emoji vale
 * um caractere); o máximo da senha é de 72 bytes em UTF-8, o limite do BCrypt. Senhas não são
 * aparadas.
 */
@Component
public class ContaValidation implements IContaValidation {

    static final int USUARIO_MAXIMO = 60;
    static final int SENHA_MINIMA = 8;
    static final int SENHA_MAXIMA_BYTES = 72;

    @Override
    public String validarNovaConta(NovaContaRequest pedido) {
        NovaContaRequest p = pedido == null ? new NovaContaRequest(null, null, null) : pedido;
        String usuario = usuario(p.usuario());
        senhaNova(MensagensConta.CAMPO_SENHA, p.senha());
        confirmacao(p.senha(), p.confirmacao());
        return usuario;
    }

    @Override
    public void validarRedefinicao(RedefinicaoSenhaRequest pedido) {
        RedefinicaoSenhaRequest p = pedido == null ? new RedefinicaoSenhaRequest(null, null) : pedido;
        senhaNova(MensagensConta.CAMPO_SENHA, p.senha());
        confirmacao(p.senha(), p.confirmacao());
    }

    @Override
    public void validarTrocaSenha(TrocaSenhaRequest pedido) {
        TrocaSenhaRequest p = pedido == null ? new TrocaSenhaRequest(null, null, null) : pedido;
        senhaAtual(p.senhaAtual());
        senhaNova(MensagensConta.CAMPO_SENHA_NOVA, p.senhaNova());
        confirmacao(p.senhaNova(), p.confirmacao());
    }

    @Override
    public String validarTrocaUsuario(TrocaUsuarioRequest pedido) {
        TrocaUsuarioRequest p = pedido == null ? new TrocaUsuarioRequest(null, null) : pedido;
        String usuario = usuario(p.usuario());
        senhaAtual(p.senhaAtual());
        return usuario;
    }

    /** Vazio depois de aparar, depois o tamanho já aparado e em minúsculas, como fica gravado. */
    private static String usuario(String usuario) {
        String aparado = usuario == null ? "" : usuario.strip();
        if (aparado.isEmpty()) {
            throw new FieldValidationException(MensagensConta.CAMPO_USUARIO, MensagensConta.USUARIO_OBRIGATORIO);
        }
        String normalizado = aparado.toLowerCase(Locale.ROOT);
        if (normalizado.codePointCount(0, normalizado.length()) > USUARIO_MAXIMO) {
            throw new FieldValidationException(MensagensConta.CAMPO_USUARIO, MensagensConta.USUARIO_LONGO);
        }
        return normalizado;
    }

    private static void senhaNova(String campo, String senha) {
        if (senha == null || senha.isEmpty()) {
            throw new FieldValidationException(campo, MensagensConta.SENHA_OBRIGATORIA);
        }
        if (senha.codePointCount(0, senha.length()) < SENHA_MINIMA) {
            throw new FieldValidationException(campo, MensagensConta.SENHA_CURTA);
        }
        if (senha.getBytes(StandardCharsets.UTF_8).length > SENHA_MAXIMA_BYTES) {
            throw new FieldValidationException(campo, MensagensConta.SENHA_LONGA);
        }
    }

    private static void confirmacao(String senha, String confirmacao) {
        if (!senha.equals(confirmacao)) {
            throw new FieldValidationException(MensagensConta.CAMPO_CONFIRMACAO, MensagensConta.CONFIRMACAO_DIFERENTE);
        }
    }

    private static void senhaAtual(String senhaAtual) {
        if (senhaAtual == null || senhaAtual.isEmpty()) {
            throw new FieldValidationException(MensagensConta.CAMPO_SENHA_ATUAL,
                    MensagensConta.SENHA_ATUAL_OBRIGATORIA);
        }
    }
}
