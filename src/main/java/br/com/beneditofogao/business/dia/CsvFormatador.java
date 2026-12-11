package br.com.beneditofogao.business.dia;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Formato dos arquivos CSV da HU-011, o do protótipo validado: UTF-8 com marca de
 * ordem de bytes, ponto e vírgula, fim de linha CRLF, valores com vírgula decimal e
 * texto livre protegido contra leitura como fórmula. Sem estado.
 */
public final class CsvFormatador {

    public static final String MARCA_DE_ORDEM_DE_BYTES = "﻿";
    public static final String SEPARADOR = ";";
    public static final String FIM_DE_LINHA = "\r\n";

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/uuuu");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATA_HORA_ESTORNO = DateTimeFormatter.ofPattern("dd/MM/uuuu 'às' HH:mm");

    private CsvFormatador() {
    }

    /** Uma linha com as células separadas por ponto e vírgula, terminada em CRLF. */
    public static String linha(String... celulas) {
        return String.join(SEPARADOR, celulas) + FIM_DE_LINHA;
    }

    /** Duas casas, vírgula decimal, sem separador de milhar; nulo vira célula vazia. */
    public static String moeda(BigDecimal valor) {
        if (valor == null) {
            return "";
        }
        return valor.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    public static String data(LocalDate data) {
        return data == null ? "" : DATA.format(data);
    }

    public static String hora(LocalTime hora) {
        return hora == null ? "" : HORA.format(hora);
    }

    /** Hora de um instante no fuso do restaurante. */
    public static String hora(OffsetDateTime instante, ZoneId fuso) {
        return instante == null ? "" : HORA.format(instante.atZoneSameInstant(fuso));
    }

    /** Data e hora do estorno, como a listagem da HU-007: {@code dd/mm/aaaa às hh:mm}. */
    public static String dataHoraEstorno(OffsetDateTime instante, ZoneId fuso) {
        return instante == null ? "" : DATA_HORA_ESTORNO.format(instante.atZoneSameInstant(fuso));
    }

    /**
     * Texto livre sempre entre aspas, com as aspas internas dobradas. O texto que
     * começa com {@code =}, {@code +}, {@code -}, {@code @}, tabulação ou retorno de
     * linha recebe um apóstrofo antes, para a planilha não o ler como fórmula.
     */
    public static String textoLivre(String texto) {
        if (texto == null || texto.isEmpty()) {
            return "\"\"";
        }
        String protegido = comecaComoFormula(texto) ? "'" + texto : texto;
        return "\"" + protegido.replace("\"", "\"\"") + "\"";
    }

    /** Sobra, Falta ou Exato pelo sinal da diferença; sem diferença, Sem conferência. */
    public static String situacao(BigDecimal diferenca) {
        if (diferenca == null) {
            return "Sem conferência";
        }
        return switch (FechamentoCalculo.situacao(diferenca)) {
            case SOBRA -> "Sobra";
            case FALTA -> "Falta";
            case EXATO -> "Exato";
        };
    }

    /** Texto da coluna Data na linha de total, com o singular para um dia. */
    public static String linhaDeTotal(int dias) {
        return "Total do período (" + dias + (dias == 1 ? " dia)" : " dias)");
    }

    private static boolean comecaComoFormula(String texto) {
        char primeiro = texto.charAt(0);
        return primeiro == '=' || primeiro == '+' || primeiro == '-' || primeiro == '@'
                || primeiro == '\t' || primeiro == '\r';
    }
}
