package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Montagem dos CSV da HU-011 a partir das leituras já feitas. */
class ExportacaoCsvMapperTest {

    private static final String BOM = "﻿";
    private static final String CRLF = "\r\n";
    private static final String CABECALHO_LISTA = "Data;Início;Fechamento;Troco que estava na gaveta;Entradas;"
            + "Despesas;Sangrias;Resultado do dia;Esperado em gaveta;Contado em gaveta;Diferença;Situação";

    private final ExportacaoCsvMapper mapper =
            new ExportacaoCsvMapper(Clock.system(ZoneId.of("America/Sao_Paulo")));

    private static BigDecimal v(String valor) {
        return valor == null ? null : new BigDecimal(valor);
    }

    private static LinhaExportacaoLista linha(String data, String inicio, String encerradoEm, String troco,
                                              String entradas, String despesas, String sangrias,
                                              String esperado, String contado, String diferenca) {
        BigDecimal resultado = v(entradas).subtract(v(despesas));
        return new LinhaExportacaoLista(LocalDate.parse(data), LocalTime.parse(inicio),
                OffsetDateTime.parse(encerradoEm), v(troco), v(entradas), v(despesas), v(sangrias), resultado,
                v(esperado), v(contado), v(diferenca));
    }

    @Test
    void listaDoExemploDoContrato() {
        List<LinhaExportacaoLista> linhas = List.of(
                linha("2026-03-11", "08:00", "2026-03-11T22:10:00-03:00", "50.00", "320.00", "40.00", "30.00",
                        "236.00", "231.00", "-5.00"),
                linha("2026-03-10", "08:05", "2026-03-11T00:45:00Z", "0.00", "150.00", "56.00", "0.00",
                        "94.00", "94.00", "0.00"));
        ExportacaoCsvMapper.TotalLista total = new ExportacaoCsvMapper.TotalLista(2, v("470.00"), v("96.00"),
                v("30.00"), v("374.00"));

        String csv = mapper.montarLista(linhas, total);

        assertEquals(BOM
                + CABECALHO_LISTA + CRLF
                + "11/03/2026;08:00;22:10;50,00;320,00;40,00;30,00;280,00;236,00;231,00;-5,00;Falta" + CRLF
                + "10/03/2026;08:05;21:45;0,00;150,00;56,00;0,00;94,00;94,00;94,00;0,00;Exato" + CRLF
                + "Total do período (2 dias);;;;470,00;96,00;30,00;374,00;;;;" + CRLF, csv);
    }

    @Test
    void diaSemConferenciaSaiComValoresDoFechamentoVazios() {
        List<LinhaExportacaoLista> linhas = List.of(linha("2026-03-09", "08:00", "2026-03-09T20:30:00-03:00",
                null, "100.00", "0.00", "0.00", null, null, null));
        ExportacaoCsvMapper.TotalLista total = new ExportacaoCsvMapper.TotalLista(1, v("100.00"), v("0.00"),
                v("0.00"), v("100.00"));

        String csv = mapper.montarLista(linhas, total);

        assertEquals(BOM
                + CABECALHO_LISTA + CRLF
                + "09/03/2026;08:00;20:30;;100,00;0,00;0,00;100,00;;;;Sem conferência" + CRLF
                + "Total do período (1 dia);;;;100,00;0,00;0,00;100,00;;;;" + CRLF, csv);
    }

    @Test
    void periodoVazioTemSoOCabecalhoEOTotalZerado() {
        String csv = mapper.montarLista(List.of(), ExportacaoCsvMapper.TotalLista.vazio());

        assertEquals(BOM
                + CABECALHO_LISTA + CRLF
                + "Total do período (0 dias);;;;0,00;0,00;0,00;0,00;;;;" + CRLF, csv);
    }

    @Test
    void cadaLinhaTemDozeColunasNaOrdemRecebida() {
        List<LinhaExportacaoLista> linhas = List.of(
                linha("2026-03-01", "09:00", "2026-03-01T18:00:00-03:00", "0", "1", "0", "0", "1", "1", "0"),
                linha("2026-03-05", "09:00", "2026-03-05T18:00:00-03:00", "0", "2", "0", "0", "2", "2", "0"));
        String csv = mapper.montarLista(linhas, new ExportacaoCsvMapper.TotalLista(2, v("3"), v("0"), v("0"),
                v("3")));

        String[] partes = csv.substring(1).split(CRLF, -1);
        assertEquals(5, partes.length);
        assertEquals("", partes[4]);
        for (int i = 0; i < 4; i++) {
            assertEquals(12, partes[i].split(";", -1).length, partes[i]);
        }
        assertEquals("01/03/2026", partes[1].split(";")[0]);
        assertEquals("05/03/2026", partes[2].split(";")[0]);
    }
}
