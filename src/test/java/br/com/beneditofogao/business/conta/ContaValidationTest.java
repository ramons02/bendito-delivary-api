package br.com.beneditofogao.business.conta;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/** Regras de campo do contrato de contas (HU-024, FR-010, FR-011, FR-017 e FR-019). */
class ContaValidationTest {

    private static final String SENHA = "senha-valida-1";

    private final ContaValidation validacao = new ContaValidation();

    private static void assertRecusa(String campo, String mensagem, Executable chamada) {
        FieldValidationException erro = assertThrows(FieldValidationException.class, chamada);
        assertEquals(campo, erro.getField());
        assertEquals(mensagem, erro.getMessage());
    }

    @Test
    void novaContaRecusaCadaCampoNaOrdemDoContrato() {
        assertRecusa("usuario", "Informe o usuário.",
                () -> validacao.validarNovaConta(new NovaContaRequest(null, null, null)));
        assertRecusa("usuario", "Informe o usuário.",
                () -> validacao.validarNovaConta(new NovaContaRequest("   ", SENHA, SENHA)));
        assertRecusa("usuario", "O usuário pode ter no máximo 60 caracteres.",
                () -> validacao.validarNovaConta(new NovaContaRequest("u".repeat(61), "", "")));
        assertRecusa("senha", "Informe a senha.",
                () -> validacao.validarNovaConta(new NovaContaRequest("ana", null, "x")));
        assertRecusa("senha", "A senha precisa ter ao menos 8 caracteres.",
                () -> validacao.validarNovaConta(new NovaContaRequest("ana", "1234567", "1234567")));
        assertRecusa("senha", "A senha é longa demais.",
                () -> validacao.validarNovaConta(new NovaContaRequest("ana", "s".repeat(73), "s".repeat(73))));
        assertRecusa("confirmacao", "A confirmação precisa ser igual à senha.",
                () -> validacao.validarNovaConta(new NovaContaRequest("ana", SENHA, SENHA + "x")));
    }

    @Test
    void pedidoNuloValeComoTodosOsCamposVazios() {
        assertRecusa("usuario", "Informe o usuário.", () -> validacao.validarNovaConta(null));
        assertRecusa("senha", "Informe a senha.", () -> validacao.validarRedefinicao(null));
        assertRecusa("senhaAtual", "Informe a senha atual.", () -> validacao.validarTrocaSenha(null));
        assertRecusa("usuario", "Informe o usuário.", () -> validacao.validarTrocaUsuario(null));
    }

    @Test
    void novaContaDevolveOUsuarioAparadoEEmMinusculas() {
        assertEquals("ana souza", validacao.validarNovaConta(new NovaContaRequest("  Ana Souza ", SENHA, SENHA)));
    }

    @Test
    void usuarioCom60CaracteresComAcentoEAceitoE61Recusado() {
        String sessenta = "é".repeat(60);
        assertEquals(sessenta, validacao.validarNovaConta(new NovaContaRequest(" " + sessenta + " ", SENHA, SENHA)));
        assertRecusa("usuario", "O usuário pode ter no máximo 60 caracteres.",
                () -> validacao.validarNovaConta(new NovaContaRequest("É".repeat(61), SENHA, SENHA)));
    }

    @Test
    void senhaDe8CaracteresEAceitaEDe7Recusada() {
        assertDoesNotThrow(() -> validacao.validarRedefinicao(new RedefinicaoSenhaRequest("12345678", "12345678")));
        assertRecusa("senha", "A senha precisa ter ao menos 8 caracteres.",
                () -> validacao.validarRedefinicao(new RedefinicaoSenhaRequest("1234567", "1234567")));
        // Sete letras com acento: 14 bytes, mas 7 caracteres.
        assertRecusa("senha", "A senha precisa ter ao menos 8 caracteres.",
                () -> validacao.validarRedefinicao(new RedefinicaoSenhaRequest("ááááááá", "ááááááá")));
    }

    @Test
    void setentaEDoisBytesAceitosESetentaETresRecusados() {
        String limite = "é".repeat(36);
        assertDoesNotThrow(() -> validacao.validarRedefinicao(new RedefinicaoSenhaRequest(limite, limite)));
        String passa = "é".repeat(36) + "a";
        assertRecusa("senha", "A senha é longa demais.",
                () -> validacao.validarRedefinicao(new RedefinicaoSenhaRequest(passa, passa)));
    }

    @Test
    void senhaComEspacosNasPontasEAceitaSemAparar() {
        assertDoesNotThrow(() -> validacao.validarRedefinicao(new RedefinicaoSenhaRequest("  senha  ", "  senha  ")));
        assertRecusa("confirmacao", "A confirmação precisa ser igual à senha.",
                () -> validacao.validarRedefinicao(new RedefinicaoSenhaRequest("  senha  ", "senha")));
    }

    @Test
    void confirmacaoVaziaOuAusenteERecusadaComoDiferente() {
        assertRecusa("confirmacao", "A confirmação precisa ser igual à senha.",
                () -> validacao.validarRedefinicao(new RedefinicaoSenhaRequest(SENHA, "")));
        assertRecusa("confirmacao", "A confirmação precisa ser igual à senha.",
                () -> validacao.validarRedefinicao(new RedefinicaoSenhaRequest(SENHA, null)));
    }

    @Test
    void trocaDeSenhaRecusaNaOrdemSenhaAtualSenhaNovaEConfirmacao() {
        assertRecusa("senhaAtual", "Informe a senha atual.",
                () -> validacao.validarTrocaSenha(new TrocaSenhaRequest("", "", "")));
        assertRecusa("senhaNova", "Informe a senha.",
                () -> validacao.validarTrocaSenha(new TrocaSenhaRequest("atual", null, "")));
        assertRecusa("senhaNova", "A senha precisa ter ao menos 8 caracteres.",
                () -> validacao.validarTrocaSenha(new TrocaSenhaRequest("atual", "curta1", "curta1")));
        assertRecusa("senhaNova", "A senha é longa demais.",
                () -> validacao.validarTrocaSenha(new TrocaSenhaRequest("atual", "s".repeat(73), "s".repeat(73))));
        assertRecusa("confirmacao", "A confirmação precisa ser igual à senha.",
                () -> validacao.validarTrocaSenha(new TrocaSenhaRequest("atual", SENHA, "outra-senha")));
        assertDoesNotThrow(() -> validacao.validarTrocaSenha(new TrocaSenhaRequest("atual", SENHA, SENHA)));
    }

    @Test
    void trocaDeUsuarioRecusaNaOrdemUsuarioESenhaAtual() {
        assertRecusa("usuario", "Informe o usuário.",
                () -> validacao.validarTrocaUsuario(new TrocaUsuarioRequest(null, " ")));
        assertRecusa("usuario", "O usuário pode ter no máximo 60 caracteres.",
                () -> validacao.validarTrocaUsuario(new TrocaUsuarioRequest("", "u".repeat(61))));
        assertRecusa("senhaAtual", "Informe a senha atual.",
                () -> validacao.validarTrocaUsuario(new TrocaUsuarioRequest("", "ana")));
        assertEquals("teste.um", validacao.validarTrocaUsuario(new TrocaUsuarioRequest("atual", "  Teste.Um ")));
    }

    @Test
    void senhaAtualSoComEspacosNaoEVazia() {
        assertEquals("ana", validacao.validarTrocaUsuario(new TrocaUsuarioRequest("   ", "ana")));
    }
}
