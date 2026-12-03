package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class HistoricoValidationTest {

    private static final String INICIAL_INVALIDA = "Informe a data inicial no formato AAAA-MM-DD.";
    private static final String FINAL_INVALIDA = "Informe a data final no formato AAAA-MM-DD.";

    private final HistoricoValidation validation = new HistoricoValidation();

    @ParameterizedTest
    @NullAndEmptySource
    void ausenteOuVazioValeComoNaoInformado(String texto) {
        PeriodoFiltro filtro = validation.interpretar(texto, texto);

        assertNull(filtro.dataInicial());
        assertNull(filtro.dataFinal());
    }

    @Test
    void aceitaDatasValidas() {
        PeriodoFiltro filtro = validation.interpretar("2026-12-01", "2024-02-29");

        assertEquals(LocalDate.of(2026, 12, 1), filtro.dataInicial());
        assertEquals(LocalDate.of(2024, 2, 29), filtro.dataFinal());
    }

    @Test
    void soUmaPontaInformada() {
        PeriodoFiltro soInicial = validation.interpretar("2026-11-29", null);
        PeriodoFiltro soFinal = validation.interpretar("", "2026-11-28");

        assertEquals(LocalDate.of(2026, 11, 29), soInicial.dataInicial());
        assertNull(soInicial.dataFinal());
        assertNull(soFinal.dataInicial());
        assertEquals(LocalDate.of(2026, 11, 28), soFinal.dataFinal());
    }

    @Test
    void inicialPosteriorAFinalEAceita() {
        PeriodoFiltro filtro = validation.interpretar("2026-11-30", "2026-11-20");

        assertEquals(LocalDate.of(2026, 11, 30), filtro.dataInicial());
        assertEquals(LocalDate.of(2026, 11, 20), filtro.dataFinal());
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-02-30", "2025-02-29", "01/12/2026", "2026-1-5", "abc", " 2026-12-01",
        "2026-12-01 ", "٢٠٢٦-١٢-٠١", "２０２６-12-01",
        "20260-12-01", "+2026-12-01", "2026-13-01", "2026-12-00", " "})
    void recusaDataInicialInvalida(String texto) {
        var ex = assertThrows(FieldValidationException.class, () -> validation.interpretar(texto, null));

        assertEquals("dataInicial", ex.getField());
        assertEquals(INICIAL_INVALIDA, ex.getMessage());
        assertEquals(INICIAL_INVALIDA, HistoricoValidation.DATA_INICIAL_INVALIDA);
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-02-30", "2025-02-29", "01/12/2026", "2026-1-5", "abc", " 2026-12-01",
        "٢٠٢٦-١٢-٠١", "20260-12-01", "2026-13-01"})
    void recusaDataFinalInvalida(String texto) {
        var ex = assertThrows(FieldValidationException.class,
                () -> validation.interpretar("2026-11-01", texto));

        assertEquals("dataFinal", ex.getField());
        assertEquals(FINAL_INVALIDA, ex.getMessage());
        assertEquals(FINAL_INVALIDA, HistoricoValidation.DATA_FINAL_INVALIDA);
    }

    @Test
    void comAsDuasInvalidasRecusaADataInicial() {
        var ex = assertThrows(FieldValidationException.class,
                () -> validation.interpretar("2026-02-30", "abc"));

        assertEquals("dataInicial", ex.getField());
        assertEquals(INICIAL_INVALIDA, ex.getMessage());
    }

    @Test
    void finalInvalidaComInicialAusenteRecusaAFinal() {
        var ex = assertThrows(FieldValidationException.class, () -> validation.interpretar(null, "2026-1-5"));

        assertEquals("dataFinal", ex.getField());
    }
}
