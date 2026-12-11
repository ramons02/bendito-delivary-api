package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Regras de formatação do CSV da HU-011. */
class CsvFormatadorTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    @ParameterizedTest
    @CsvSource({
        "0, '0,00'",
        "0.00, '0,00'",
        "1234.5, '1234,50'",
        "-50, '-50,00'",
        "99999.99, '99999,99'",
        "1234567.80, '1234567,80'"
    })
    void moedaComDuasCasasVirgulaDecimalSemMilhar(String valor, String esperado) {
        assertEquals(esperado, CsvFormatador.moeda(new BigDecimal(valor)));
    }

    @Test
    void moedaNulaViraCelulaVazia() {
        assertEquals("", CsvFormatador.moeda(null));
    }

    @Test
    void dataEHora() {
        assertEquals("11/03/2026", CsvFormatador.data(LocalDate.of(2026, 3, 11)));
        assertEquals("08:05", CsvFormatador.hora(LocalTime.of(8, 5, 59)));
    }

    @Test
    void horaDeUmInstanteNoFusoDoRestaurante() {
        OffsetDateTime utc = OffsetDateTime.of(2026, 3, 12, 1, 10, 0, 0, ZoneOffset.UTC);
        assertEquals("22:10", CsvFormatador.hora(utc, FUSO));
        assertEquals("", CsvFormatador.hora((OffsetDateTime) null, FUSO));
    }

    @Test
    void dataEHoraDoEstornoNoFusoDoRestaurante() {
        OffsetDateTime estorno = OffsetDateTime.of(2026, 3, 11, 17, 25, 0, 0, ZoneOffset.UTC);
        assertEquals("11/03/2026 às 14:25", CsvFormatador.dataHoraEstorno(estorno, FUSO));
        // Depois da meia-noite local o estorno leva a data dele, não a do dia de caixa.
        OffsetDateTime madrugada = OffsetDateTime.of(2026, 3, 12, 3, 5, 0, 0, ZoneOffset.UTC);
        assertEquals("12/03/2026 às 00:05", CsvFormatador.dataHoraEstorno(madrugada, FUSO));
        assertEquals("", CsvFormatador.dataHoraEstorno(null, FUSO));
    }

    @Test
    void textoLivreSempreEntreAspasComAspasDobradas() {
        assertEquals("\"Venda do balcão\"", CsvFormatador.textoLivre("Venda do balcão"));
        assertEquals("\"Pedido 1, Ana; sem cebola\"", CsvFormatador.textoLivre("Pedido 1, Ana; sem cebola"));
        assertEquals("\"Marmita \"\"grande\"\"\"", CsvFormatador.textoLivre("Marmita \"grande\""));
        assertEquals("\"linha 1\nlinha 2\"", CsvFormatador.textoLivre("linha 1\nlinha 2"));
        assertEquals("\"\"", CsvFormatador.textoLivre(""));
        assertEquals("\"\"", CsvFormatador.textoLivre(null));
    }

    @ParameterizedTest
    @CsvSource(value = {
        "=SOMA(A1)|\"'=SOMA(A1)\"",
        "+5|\"'+5\"",
        "-5|\"'-5\"",
        "@cmd|\"'@cmd\""
    }, delimiter = '|', quoteCharacter = '`')
    void textoLivreQueComecaComoFormulaRecebeApostrofo(String texto, String esperado) {
        assertEquals(esperado, CsvFormatador.textoLivre(texto));
    }

    @Test
    void textoLivreQueComecaComTabulacaoOuRetornoRecebeApostrofo() {
        assertEquals("\"'\tx\"", CsvFormatador.textoLivre("\tx"));
        assertEquals("\"'\rx\"", CsvFormatador.textoLivre("\rx"));
        assertEquals("\"a=b\"", CsvFormatador.textoLivre("a=b"));
    }

    @Test
    void situacaoPeloSinalDaDiferenca() {
        assertEquals("Sobra", CsvFormatador.situacao(new BigDecimal("5.00")));
        assertEquals("Falta", CsvFormatador.situacao(new BigDecimal("-5.00")));
        assertEquals("Exato", CsvFormatador.situacao(new BigDecimal("0.00")));
        assertEquals("Sem conferência", CsvFormatador.situacao(null));
    }

    @Test
    void linhaDeTotalNoSingularENoPlural() {
        assertEquals("Total do período (0 dias)", CsvFormatador.linhaDeTotal(0));
        assertEquals("Total do período (1 dia)", CsvFormatador.linhaDeTotal(1));
        assertEquals("Total do período (2 dias)", CsvFormatador.linhaDeTotal(2));
    }

    @Test
    void linhaComPontoEVirgulaECrlfEMarcaDeOrdemDeBytes() {
        assertEquals("a;;b\r\n", CsvFormatador.linha("a", "", "b"));
        assertEquals("\r\n", CsvFormatador.linha());
        assertEquals("﻿", CsvFormatador.MARCA_DE_ORDEM_DE_BYTES);
        assertEquals(";", CsvFormatador.SEPARADOR);
        assertEquals("\r\n", CsvFormatador.FIM_DE_LINHA);
    }
}
