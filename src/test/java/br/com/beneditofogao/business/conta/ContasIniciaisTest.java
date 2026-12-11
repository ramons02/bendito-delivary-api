package br.com.beneditofogao.business.conta;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Contas iniciais lidas do ambiente (HU-024, FR-002 e FR-003), com as regras de validação da
 * spec 013 (FR-017 e FR-029): os casos que estavam na antiga credencial do administrador, agora
 * conferidos por {@link ContasIniciais#ler()}.
 */
class ContasIniciaisTest {

    /** Resumo no formato BCrypt, sem senha real por trás: só o formato é conferido aqui. */
    private static final String CORPO_DO_RESUMO = "$12$" + "a".repeat(53);
    private static final String RESUMO = "$2a" + CORPO_DO_RESUMO;
    private static final String RESUMO_YURE = "$2b$12$" + "y".repeat(53);
    private static final String RESUMO_ANA = "$2y$12$" + "n".repeat(53);

    private static List<ContasIniciais.Conta> ler(String usuario, String resumo) {
        return new ContasIniciais(usuario, resumo).ler();
    }

    private static List<ContasIniciais.Conta> ler(String usuario, String resumo, String extras) {
        return new ContasIniciais(usuario, resumo, extras).ler();
    }

    @Test
    void usuarioEAparadoEGuardadoEmMinusculas() {
        assertEquals(List.of(new ContasIniciais.Conta("admin", RESUMO)), ler("  Admin ", RESUMO));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void usuarioAusenteOuVazioImpedeASubida(String usuario) {
        IllegalStateException erro = assertThrows(IllegalStateException.class, () -> ler(usuario, RESUMO));
        assertTrue(erro.getMessage().contains("ADMIN_USUARIO"));
    }

    @Test
    void usuarioCom61CaracteresImpedeASubidaE60SaoAceitos() {
        String longo = "u".repeat(61);
        IllegalStateException erro = assertThrows(IllegalStateException.class, () -> ler(longo, RESUMO));
        assertTrue(erro.getMessage().contains("ADMIN_USUARIO"));
        assertFalse(erro.getMessage().contains(longo));
        assertEquals("u".repeat(60), ler("u".repeat(60), RESUMO).get(0).usuario());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"abc", "$1$12$aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
            "$2a$12$curto", "$2x$12$aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})
    void resumoAusenteOuForaDoFormatoImpedeASubidaSemMostrarOValor(String resumo) {
        IllegalStateException erro = assertThrows(IllegalStateException.class, () -> ler("admin", resumo));
        assertTrue(erro.getMessage().contains("ADMIN_SENHA_HASH"));
        if (resumo != null && !resumo.isEmpty()) {
            assertFalse(erro.getMessage().contains(resumo));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"$2a", "$2b", "$2y"})
    void aceitaOsTresPrefixosDoBcrypt(String prefixo) {
        assertEquals(prefixo + CORPO_DO_RESUMO, ler("admin", prefixo + CORPO_DO_RESUMO).get(0).senhaResumo());
    }

    @Test
    void textoNaoMostraNenhumResumo() {
        ContasIniciais contas = new ContasIniciais("admin", RESUMO, "yure:" + RESUMO_YURE);
        assertFalse(contas.toString().contains(RESUMO));
        assertFalse(contas.toString().contains(RESUMO_YURE));
        List<ContasIniciais.Conta> lidas = contas.ler();
        assertFalse(lidas.get(0).toString().contains(RESUMO));
        assertFalse(lidas.get(1).toString().contains(RESUMO_YURE));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void semExtrasFicaSoAContaPrincipal(String extras) {
        assertEquals(List.of(new ContasIniciais.Conta("admin", RESUMO)), ler("admin", RESUMO, extras));
    }

    @Test
    void leAsContasExtrasAparandoEEmMinusculasComAPrincipalPrimeiro() {
        assertEquals(List.of(new ContasIniciais.Conta("admin", RESUMO),
                new ContasIniciais.Conta("yure", RESUMO_YURE),
                new ContasIniciais.Conta("ana", RESUMO_ANA)),
                ler("admin", RESUMO, " Yure :" + RESUMO_YURE + " ; ANA:" + RESUMO_ANA));
    }

    @ParameterizedTest
    @ValueSource(strings = {"yure", "yure;", ":$2b$12$yyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyy", "yure:",
            "yure:abc", "yure:$2a$12$curto"})
    void contaExtraForaDaRegraImpedeASubidaSemMostrarOValor(String extras) {
        IllegalStateException erro = assertThrows(IllegalStateException.class, () -> ler("admin", RESUMO, extras));
        assertTrue(erro.getMessage().contains("ADMIN_CONTAS_EXTRAS"), erro.getMessage());
        assertFalse(erro.getMessage().contains("yure"));
        assertFalse(erro.getMessage().contains(RESUMO_YURE));
    }

    @Test
    void usuarioExtraLongoDemaisImpedeASubida() {
        IllegalStateException erro = assertThrows(IllegalStateException.class,
                () -> ler("admin", RESUMO, "u".repeat(61) + ":" + RESUMO_YURE));
        assertTrue(erro.getMessage().contains("ADMIN_CONTAS_EXTRAS"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "yure"})
    void usuarioRepetidoImpedeASubida(String repetido) {
        assertThrows(IllegalStateException.class,
                () -> ler("admin", RESUMO, "yure:" + RESUMO_YURE + ";" + repetido + ":" + RESUMO_ANA));
    }

    @Test
    void aceitaAteDezContasExtras() {
        String dez = IntStream.rangeClosed(1, 10).mapToObj(i -> "u" + i + ":" + RESUMO_YURE)
                .collect(Collectors.joining(";"));
        assertEquals(11, ler("admin", RESUMO, dez).size());
        assertThrows(IllegalStateException.class, () -> ler("admin", RESUMO, dez + ";u11:" + RESUMO_YURE));
    }

    @Test
    void construtorNaoValidaAsVariaveis() {
        assertDoesNotThrow(() -> new ContasIniciais(null, null, null));
        assertDoesNotThrow(() -> new ContasIniciais("", "abc", "yure"));
        assertDoesNotThrow(() -> new ContasIniciais("u".repeat(61), RESUMO));
        assertThrows(IllegalStateException.class, () -> new ContasIniciais("", "abc", "yure").ler());
    }
}
