package br.com.beneditofogao.business.dia;

import static br.com.beneditofogao.business.dia.FechamentoMensagens.CAMPO_TROCO_INICIAL;
import static br.com.beneditofogao.business.dia.FechamentoMensagens.CAMPO_VALOR_CONTADO;
import static br.com.beneditofogao.business.dia.FechamentoMensagens.CAMPO_VALOR_ESPERADO;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class FechamentoValidationTest {

    private final FechamentoValidation validation = new FechamentoValidation();

    private static FechamentoEntradaDTO entrada(String contado, String troco, String esperado) {
        return new FechamentoEntradaDTO("17", contado, troco, esperado);
    }

    private void recusa(FechamentoEntradaDTO entrada, boolean exigirEsperado, String campo, String mensagem) {
        var ex = assertThrows(FieldValidationException.class, () -> validation.validar(entrada, exigirEsperado));
        assertEquals(campo, ex.getField());
        assertEquals(mensagem, ex.getMessage());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "abc", "1e2", "+5", "-5", "1,50", "1.2.3", "."})
    void contadoInvalido(String contado) {
        recusa(entrada(contado, null, null), false, CAMPO_VALOR_CONTADO,
                FechamentoMensagens.VALOR_CONTADO_INVALIDO);
    }

    @ParameterizedTest
    @ValueSource(strings = {"10.555", "-5.555", "0.001"})
    void contadoComMaisDeDuasCasas(String contado) {
        recusa(entrada(contado, null, null), false, CAMPO_VALOR_CONTADO, FechamentoMensagens.VALOR_CONTADO_CASAS);
    }

    @Test
    void contadoAcimaDoTeto() {
        recusa(entrada("1000000.00", null, null), false, CAMPO_VALOR_CONTADO,
                FechamentoMensagens.VALOR_CONTADO_TETO);
    }

    @Test
    void contadoNoTetoEZeroSaoAceitos() {
        assertEquals(new BigDecimal("999999.99"), validation.validar(entrada("999999.99", null, null), false)
                .valorContado());
        assertEquals(new BigDecimal("0.00"), validation.validar(entrada("0", null, null), false).valorContado());
    }

    @Test
    void espacosNasPontasSaoAceitos() {
        ValoresFechamento valores = validation.validar(entrada(" 80.5 ", " 20 ", null), false);
        assertEquals(new BigDecimal("80.50"), valores.valorContado());
        assertEquals(new BigDecimal("20.00"), valores.trocoInicial());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void trocoAusenteValeZero(String troco) {
        assertEquals(new BigDecimal("0.00"), validation.validar(entrada("10", troco, null), false).trocoInicial());
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "abc", "1e2", "+5"})
    void trocoInvalido(String troco) {
        recusa(entrada("10", troco, null), false, CAMPO_TROCO_INICIAL, FechamentoMensagens.TROCO_INICIAL_INVALIDO);
    }

    @Test
    void trocoComMaisDeDuasCasas() {
        recusa(entrada("10", "1.555", null), false, CAMPO_TROCO_INICIAL, FechamentoMensagens.TROCO_INICIAL_CASAS);
    }

    @Test
    void trocoAcimaDoTeto() {
        recusa(entrada("10", "1000000", null), false, CAMPO_TROCO_INICIAL, FechamentoMensagens.TROCO_INICIAL_TETO);
    }

    @Test
    void esperadoIgnoradoNaConferencia() {
        assertNull(validation.validar(entrada("10", null, "abc"), false).valorEsperado());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "abc", "10.555", "1e2"})
    void esperadoInvalidoNoEncerramento(String esperado) {
        recusa(entrada("10", null, esperado), true, CAMPO_VALOR_ESPERADO,
                FechamentoMensagens.VALOR_ESPERADO_INVALIDO);
    }

    @Test
    void esperadoNegativoEAceitoNoEncerramento() {
        assertEquals(new BigDecimal("-45.00"), validation.validar(entrada("0", null, "-45"), true).valorEsperado());
    }

    @Test
    void ordemContadoTrocoEsperado() {
        recusa(entrada("abc", "abc", "abc"), true, CAMPO_VALOR_CONTADO, FechamentoMensagens.VALOR_CONTADO_INVALIDO);
        recusa(entrada("10", "abc", "abc"), true, CAMPO_TROCO_INICIAL, FechamentoMensagens.TROCO_INICIAL_INVALIDO);
        recusa(entrada("10", "5", "abc"), true, CAMPO_VALOR_ESPERADO, FechamentoMensagens.VALOR_ESPERADO_INVALIDO);
    }

    @Test
    void textoCompletoDasMensagensDeCampo() {
        assertEquals("[valorContado] Informe o valor contado na gaveta.",
                FechamentoMensagens.comCampo(CAMPO_VALOR_CONTADO, FechamentoMensagens.VALOR_CONTADO_INVALIDO));
        assertEquals("[valorContado] Use no máximo duas casas decimais.",
                FechamentoMensagens.comCampo(CAMPO_VALOR_CONTADO, FechamentoMensagens.VALOR_CONTADO_CASAS));
        assertEquals("[valorContado] O valor contado deve ser de no máximo R$ 999.999,99.",
                FechamentoMensagens.comCampo(CAMPO_VALOR_CONTADO, FechamentoMensagens.VALOR_CONTADO_TETO));
        assertEquals("[trocoInicial] Informe um valor válido ou deixe em branco.",
                FechamentoMensagens.comCampo(CAMPO_TROCO_INICIAL, FechamentoMensagens.TROCO_INICIAL_INVALIDO));
        assertEquals("[trocoInicial] Use no máximo duas casas decimais.",
                FechamentoMensagens.comCampo(CAMPO_TROCO_INICIAL, FechamentoMensagens.TROCO_INICIAL_CASAS));
        assertEquals("[trocoInicial] O troco que estava na gaveta deve ser de no máximo R$ 999.999,99.",
                FechamentoMensagens.comCampo(CAMPO_TROCO_INICIAL, FechamentoMensagens.TROCO_INICIAL_TETO));
        assertEquals("[valorEsperado] Confira o caixa antes de confirmar o fechamento.",
                FechamentoMensagens.comCampo(CAMPO_VALOR_ESPERADO, FechamentoMensagens.VALOR_ESPERADO_INVALIDO));
        assertEquals("Os lançamentos do dia mudaram depois da conferência. Confira o caixa de novo.",
                FechamentoMensagens.CONFERENCIA_DESATUALIZADA);
    }
}
