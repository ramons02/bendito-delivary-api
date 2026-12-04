package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

/**
 * Casos do valor da venda, agora na regra compartilhada. LancamentoValidationTest e
 * LancamentoTrocoValidationTest continuam passando sem alteração sobre a validação que
 * passou a usá-la.
 */
class ValorDecimalFormatoTest {

    @ParameterizedTest
    @ValueSource(strings = {"0.01", "99999.99", "100000.00", "10.555", "-5.00", "64", "64.", "007.50"})
    void aceitaOFormato(String texto) {
        assertTrue(ValorDecimalFormato.ler(texto).isPresent(), texto);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"abc", "1e3", "+5", "", "   ", "1,50", ".5", "1.2.3", "١٢", "--1"})
    void recusaOFormato(String texto) {
        assertTrue(ValorDecimalFormato.ler(texto).isEmpty(), String.valueOf(texto));
    }

    @Test
    void aparaAsPontas() {
        assertEquals(new BigDecimal("32.50"), ValorDecimalFormato.ler("  32.50 ").orElseThrow());
    }

    @Test
    void confereCasasDecimais() {
        assertTrue(ValorDecimalFormato.casasDecimaisValidas(ler("0.01")));
        assertTrue(ValorDecimalFormato.casasDecimaisValidas(ler("64")));
        assertFalse(ValorDecimalFormato.casasDecimaisValidas(ler("10.555")));
    }

    @Test
    void confereMaiorQueZero() {
        assertTrue(ValorDecimalFormato.maiorQueZero(ler("0.01")));
        assertFalse(ValorDecimalFormato.maiorQueZero(ler("0")));
        assertFalse(ValorDecimalFormato.maiorQueZero(ler("-5.00")));
    }

    @Test
    void confereOTeto() {
        assertTrue(ValorDecimalFormato.dentroDoTeto(ler("99999.99")));
        assertFalse(ValorDecimalFormato.dentroDoTeto(ler("100000.00")));
        assertEquals(new BigDecimal("99999.99"), ValorDecimalFormato.TETO);
    }

    private BigDecimal ler(String texto) {
        return ValorDecimalFormato.ler(texto).orElseThrow();
    }
}
