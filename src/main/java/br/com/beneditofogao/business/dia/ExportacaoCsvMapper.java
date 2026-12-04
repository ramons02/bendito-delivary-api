package br.com.beneditofogao.business.dia;

import static br.com.beneditofogao.business.dia.CsvFormatador.linha;
import static br.com.beneditofogao.business.dia.CsvFormatador.moeda;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Monta o texto dos arquivos CSV da HU-011 a partir das leituras já feitas pelo
 * serviço, com o formato do {@link CsvFormatador}. Não lê nada.
 */
@Component
public class ExportacaoCsvMapper {

    static final String[] CABECALHO_LISTA = {"Data", "Início", "Fechamento", "Troco que estava na gaveta",
        "Entradas", "Despesas", "Sangrias", "Resultado do dia", "Esperado em gaveta", "Contado em gaveta",
        "Diferença", "Situação"};

    private final ZoneId fuso;

    public ExportacaoCsvMapper(Clock relogio) {
        this.fuso = relogio.getZone();
    }

    /** Totais da linha final da lista: quantidade de dias e as quatro somas. */
    public record TotalLista(int dias, BigDecimal entradas, BigDecimal despesas, BigDecimal sangrias,
                             BigDecimal resultado) {

        public static TotalLista vazio() {
            return new TotalLista(0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }
    }

    /** Cabeçalho, uma linha por dia na ordem recebida e a linha de total. */
    public String montarLista(List<LinhaExportacaoLista> linhas, TotalLista total) {
        StringBuilder csv = new StringBuilder(CsvFormatador.MARCA_DE_ORDEM_DE_BYTES);
        csv.append(linha(CABECALHO_LISTA));
        for (LinhaExportacaoLista dia : linhas) {
            csv.append(linha(
                    CsvFormatador.data(dia.dataInicio()),
                    CsvFormatador.hora(dia.horaInicio()),
                    CsvFormatador.hora(dia.encerradoEm(), fuso),
                    moeda(dia.trocoInicial()),
                    moeda(dia.totalEntradas()),
                    moeda(dia.despesas()),
                    moeda(dia.sangrias()),
                    moeda(dia.resultado()),
                    moeda(dia.valorEsperado()),
                    moeda(dia.valorContado()),
                    moeda(dia.diferenca()),
                    CsvFormatador.situacao(dia.diferenca())));
        }
        csv.append(linha(CsvFormatador.linhaDeTotal(total.dias()), "", "", "",
                moeda(total.entradas()), moeda(total.despesas()), moeda(total.sangrias()),
                moeda(total.resultado()), "", "", "", ""));
        return csv.toString();
    }
}
