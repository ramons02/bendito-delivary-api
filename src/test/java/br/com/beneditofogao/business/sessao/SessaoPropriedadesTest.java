package br.com.beneditofogao.business.sessao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Parâmetros da sessão e do bloqueio lidos do ambiente na subida (spec 013, FR-028 e cenário 15). */
class SessaoPropriedadesTest {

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
