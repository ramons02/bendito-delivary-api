package br.com.beneditofogao.business.sessao;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import org.springframework.stereotype.Component;

@Component
public class SessaoValidation implements ISessaoValidation {

    static final String CAMPO_USUARIO = "usuario";
    static final String CAMPO_SENHA = "senha";

    @Override
    public void validar(EntradaRequest entrada) {
        String usuario = entrada == null ? null : entrada.usuario();
        if (usuario == null || usuario.strip().isEmpty()) {
            throw new FieldValidationException(CAMPO_USUARIO, MensagensSessao.CREDENCIAIS_OBRIGATORIAS);
        }
        String senha = entrada.senha();
        if (senha == null || senha.isEmpty()) {
            throw new FieldValidationException(CAMPO_SENHA, MensagensSessao.CREDENCIAIS_OBRIGATORIAS);
        }
    }
}
