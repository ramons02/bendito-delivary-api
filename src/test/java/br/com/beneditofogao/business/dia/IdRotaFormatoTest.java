package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class IdRotaFormatoTest {

    @Test
    void aceitaDigitosAscii() {
        assertEquals(Optional.of(17L), IdRotaFormato.interpretar("17"));
    }

    @Test
    void aceitaZerosAEsquerda() {
        assertEquals(Optional.of(17L), IdRotaFormato.interpretar("017"));
    }

    @Test
    void aceitaZero() {
        assertEquals(Optional.of(0L), IdRotaFormato.interpretar("0"));
    }

    @Test
    void aceitaOMaiorLong() {
        assertEquals(Optional.of(Long.MAX_VALUE), IdRotaFormato.interpretar(String.valueOf(Long.MAX_VALUE)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "atual", "", "+17", "-1", " 17", "17 ", " 17 ", "١٧",
            "99999999999999999999", "1.5", "17a"})
    void recusaOQueNaoSaoDigitosAsciiNoAlcanceDeLong(String id) {
        assertTrue(IdRotaFormato.interpretar(id).isEmpty());
    }

    @Test
    void recusaNulo() {
        assertTrue(IdRotaFormato.interpretar(null).isEmpty());
    }
}
