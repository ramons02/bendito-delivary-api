package br.com.beneditofogao.business.sessao;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class SessaoValidationTest {

    private final SessaoValidation validation = new SessaoValidation();

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    void usuarioAusenteVazioOuSoDeEspacosERecusadoNoCampoUsuario(String usuario) {
        assertRecusa("usuario", new EntradaRequest(usuario, "senha"));
    }

    @Test
    void corpoAusenteERecusadoNoCampoUsuario() {
        assertRecusa("usuario", null);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void senhaAusenteOuVaziaERecusadaNoCampoSenha(String senha) {
        assertRecusa("senha", new EntradaRequest("admin", senha));
    }

    @Test
    void usuarioEConferidoAntesDaSenha() {
        assertRecusa("usuario", new EntradaRequest(" ", null));
    }

    @Test
    void senhaSoDeEspacosValeComoPreenchida() {
        assertDoesNotThrow(() -> validation.validar(new EntradaRequest("admin", "   ")));
    }

    @Test
    void camposPreenchidosPassam() {
        assertDoesNotThrow(() -> validation.validar(new EntradaRequest("  ADMIN ", "x")));
    }

    private void assertRecusa(String campo, EntradaRequest entrada) {
        FieldValidationException erro = assertThrows(FieldValidationException.class,
                () -> validation.validar(entrada));
        assertEquals(campo, erro.getField());
        assertEquals("Informe o usuário e a senha.", erro.getMessage());
    }
}
