package br.com.beneditofogao.business.sessao;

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

/** Outros administradores de {@code ADMIN_CONTAS_EXTRAS}, além da conta principal. */
class CredencialAdministradorContasExtrasTest {

    private static final String RESUMO = "$2a$12$" + "a".repeat(53);
    private static final String RESUMO_YURE = "$2b$12$" + "y".repeat(53);
    private static final String RESUMO_ANA = "$2y$12$" + "n".repeat(53);

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void semExtrasFicaSoAContaPrincipal(String extras) {
        CredencialAdministrador credencial = new CredencialAdministrador("admin", RESUMO, extras);
        assertEquals(List.of(new CredencialAdministrador.Conta("admin", RESUMO)), credencial.contas());
    }

    @Test
    void leAsContasExtrasAparandoEEmMinusculas() {
        CredencialAdministrador credencial = new CredencialAdministrador("admin", RESUMO,
                " Yure :" + RESUMO_YURE + " ; ANA:" + RESUMO_ANA);
        assertEquals(List.of(new CredencialAdministrador.Conta("admin", RESUMO),
                new CredencialAdministrador.Conta("yure", RESUMO_YURE),
                new CredencialAdministrador.Conta("ana", RESUMO_ANA)), credencial.contas());
        assertEquals("admin", credencial.usuario());
        assertEquals(RESUMO, credencial.senhaResumo());
    }

    @Test
    void buscaAContaPeloUsuario() {
        CredencialAdministrador credencial = new CredencialAdministrador("admin", RESUMO, "yure:" + RESUMO_YURE);
        assertEquals(RESUMO_YURE, credencial.buscar("yure").orElseThrow().senhaResumo());
        assertEquals(RESUMO, credencial.buscar("admin").orElseThrow().senhaResumo());
        assertTrue(credencial.buscar("ana").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"yure", "yure;", ":$2b$12$yyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyy", "yure:", "yure:abc", "yure:$2a$12$curto"})
    void contaExtraForaDaRegraImpedeASubidaSemMostrarOValor(String extras) {
        IllegalStateException erro = assertThrows(IllegalStateException.class,
                () -> new CredencialAdministrador("admin", RESUMO, extras));
        assertTrue(erro.getMessage().contains("ADMIN_CONTAS_EXTRAS"), erro.getMessage());
        assertFalse(erro.getMessage().contains("yure"));
        assertFalse(erro.getMessage().contains(RESUMO_YURE));
    }

    @Test
    void usuarioExtraLongoDemaisImpedeASubida() {
        IllegalStateException erro = assertThrows(IllegalStateException.class,
                () -> new CredencialAdministrador("admin", RESUMO, "u".repeat(61) + ":" + RESUMO_YURE));
        assertTrue(erro.getMessage().contains("ADMIN_CONTAS_EXTRAS"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "yure"})
    void usuarioRepetidoImpedeASubida(String repetido) {
        assertThrows(IllegalStateException.class, () -> new CredencialAdministrador("admin", RESUMO,
                "yure:" + RESUMO_YURE + ";" + repetido + ":" + RESUMO_ANA));
    }

    @Test
    void aceitaAteDezContasExtras() {
        String dez = IntStream.rangeClosed(1, 10).mapToObj(i -> "u" + i + ":" + RESUMO_YURE)
                .collect(Collectors.joining(";"));
        assertEquals(11, new CredencialAdministrador("admin", RESUMO, dez).contas().size());
        assertThrows(IllegalStateException.class,
                () -> new CredencialAdministrador("admin", RESUMO, dez + ";u11:" + RESUMO_YURE));
    }

    @Test
    void textoNaoMostraNenhumResumo() {
        CredencialAdministrador credencial = new CredencialAdministrador("admin", RESUMO, "yure:" + RESUMO_YURE);
        assertFalse(credencial.toString().contains(RESUMO));
        assertFalse(credencial.toString().contains(RESUMO_YURE));
        assertFalse(credencial.contas().get(1).toString().contains(RESUMO_YURE));
    }
}
