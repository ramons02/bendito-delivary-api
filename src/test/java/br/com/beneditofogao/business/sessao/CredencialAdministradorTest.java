package br.com.beneditofogao.business.sessao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Credencial e parâmetros lidos do ambiente na subida (FR-017, FR-028 e cenário 15). */
class CredencialAdministradorTest {

    /** Resumo no formato BCrypt, sem senha real por trás: só o formato é conferido aqui. */
    private static final String CORPO_DO_RESUMO = "$12$" + "a".repeat(53);
    private static final String RESUMO = "$2a" + CORPO_DO_RESUMO;

    @Test
    void usuarioEAparadoEGuardadoEmMinusculas() {
        CredencialAdministrador credencial = new CredencialAdministrador("  Admin ", RESUMO);
        assertEquals("admin", credencial.usuario());
        assertEquals(RESUMO, credencial.senhaResumo());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void usuarioAusenteOuVazioImpedeASubida(String usuario) {
        IllegalStateException erro = assertThrows(IllegalStateException.class,
                () -> new CredencialAdministrador(usuario, RESUMO));
        assertTrue(erro.getMessage().contains("ADMIN_USUARIO"));
    }

    @Test
    void usuarioCom61CaracteresImpedeASubidaE60SaoAceitos() {
        String longo = "u".repeat(61);
        IllegalStateException erro = assertThrows(IllegalStateException.class,
                () -> new CredencialAdministrador(longo, RESUMO));
        assertTrue(erro.getMessage().contains("ADMIN_USUARIO"));
        assertFalse(erro.getMessage().contains(longo));
        assertEquals("u".repeat(60), new CredencialAdministrador("u".repeat(60), RESUMO).usuario());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"abc", "$1$12$aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
            "$2a$12$curto", "$2x$12$aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})
    void resumoAusenteOuForaDoFormatoImpedeASubidaSemMostrarOValor(String resumo) {
        IllegalStateException erro = assertThrows(IllegalStateException.class,
                () -> new CredencialAdministrador("admin", resumo));
        assertTrue(erro.getMessage().contains("ADMIN_SENHA_HASH"));
        if (resumo != null && !resumo.isEmpty()) {
            assertFalse(erro.getMessage().contains(resumo));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"$2a", "$2b", "$2y"})
    void aceitaOsTresPrefixosDoBcrypt(String prefixo) {
        assertEquals(prefixo + CORPO_DO_RESUMO,
                new CredencialAdministrador("admin", prefixo + CORPO_DO_RESUMO).senhaResumo());
    }

    @Test
    void textoDaCredencialNaoMostraOResumo() {
        assertFalse(new CredencialAdministrador("admin", RESUMO).toString().contains(RESUMO));
    }

    @Test
    void parametrosTemOsPadroesDaHistoria() {
        SessaoPropriedades padrao = new SessaoPropriedades(null, null, null, null);
        assertEquals(8, padrao.duracaoHoras());
        assertEquals(5, padrao.maxTentativas());
        assertEquals(30, padrao.bloqueioSegundos());
        assertTrue(padrao.cookieSeguro());
        SessaoPropriedades vazio = new SessaoPropriedades("", " ", "", "");
        assertEquals(8, vazio.duracaoHoras());
        assertTrue(vazio.cookieSeguro());
    }

    @Test
    void parametrosAceitamOsLimitesEOCookieSemSecure() {
        SessaoPropriedades minimo = new SessaoPropriedades("1", "1", "1", "false");
        assertEquals(1, minimo.duracaoHoras());
        assertEquals(1, minimo.maxTentativas());
        assertEquals(1, minimo.bloqueioSegundos());
        assertFalse(minimo.cookieSeguro());
        SessaoPropriedades maximo = new SessaoPropriedades("24", "20", "3600", "TRUE");
        assertEquals(24, maximo.duracaoHoras());
        assertEquals(20, maximo.maxTentativas());
        assertEquals(3600, maximo.bloqueioSegundos());
        assertTrue(maximo.cookieSeguro());
    }

    @Test
    void sessaoHorasZeroOuAcimaDoLimiteImpedeASubida() {
        assertVariavel("SESSAO_HORAS", () -> new SessaoPropriedades("0", null, null, null));
        assertVariavel("SESSAO_HORAS", () -> new SessaoPropriedades("25", null, null, null));
        assertVariavel("SESSAO_HORAS", () -> new SessaoPropriedades("oito", null, null, null));
    }

    @Test
    void tentativasEBloqueioForaDosLimitesImpedemASubida() {
        assertVariavel("LOGIN_MAX_TENTATIVAS", () -> new SessaoPropriedades(null, "0", null, null));
        assertVariavel("LOGIN_MAX_TENTATIVAS", () -> new SessaoPropriedades(null, "21", null, null));
        assertVariavel("LOGIN_BLOQUEIO_SEGUNDOS", () -> new SessaoPropriedades(null, null, "0", null));
        assertVariavel("LOGIN_BLOQUEIO_SEGUNDOS", () -> new SessaoPropriedades(null, null, "3601", null));
        assertVariavel("SESSAO_COOKIE_SEGURO", () -> new SessaoPropriedades(null, null, null, "talvez"));
    }

    private static void assertVariavel(String variavel, Runnable construcao) {
        IllegalStateException erro = assertThrows(IllegalStateException.class, construcao::run);
        assertTrue(erro.getMessage().contains(variavel), erro.getMessage());
    }
}
