package br.com.beneditofogao.business.dia;

import static br.com.beneditofogao.business.dia.CsvFormatador.linha;
import static br.com.beneditofogao.business.dia.CsvFormatador.moeda;

import br.com.beneditofogao.business.lancamento.LancamentoModel;
import br.com.beneditofogao.business.lancamento.LancamentoTipo;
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

    static final String[] CABECALHO_MOVIMENTACOES = {"Horário", "Tipo", "Descrição", "Canal ou categoria",
        "Pagamento ou origem", "Valor", "Situação", "Estornada em"};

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

    /**
     * Bloco do resumo, bloco de itens vendidos só quando a relação não está vazia e
     * bloco das movimentações na ordem recebida, separados por uma linha vazia. O
     * resultado do dia é entradas menos despesas, sem a sangria (Artigo VIII).
     */
    public String montarDetalhe(DiaModel dia, ResumoDiaTotais totais, FechamentoValores fechamento,
                                List<ItemVendidoDetalheDTO> itens, List<LancamentoModel> movimentacoes) {
        StringBuilder csv = new StringBuilder(CsvFormatador.MARCA_DE_ORDEM_DE_BYTES);
        csv.append(linha("Resumo do dia"))
                .append(linha("Data", CsvFormatador.data(dia.getDataInicio())))
                .append(linha("Início", CsvFormatador.hora(dia.getHoraInicio())))
                .append(linha("Fechamento", CsvFormatador.hora(dia.getEncerradoEm(), fuso)))
                .append(linha("Troco que estava na gaveta", moeda(fechamento.trocoInicial())))
                .append(linha("Entradas", moeda(totais.totalEntradas())))
                .append(linha("Despesas", moeda(totais.despesas())))
                .append(linha("Sangrias", moeda(totais.sangrias())))
                .append(linha("Resultado do dia", moeda(totais.totalEntradas().subtract(totais.despesas()))))
                .append(linha("Esperado em gaveta", moeda(fechamento.valorEsperado())))
                .append(linha("Contado em gaveta", moeda(fechamento.valorContado())))
                .append(linha("Diferença", moeda(fechamento.diferenca())))
                .append(linha("Situação", CsvFormatador.situacao(fechamento.diferenca())))
                .append(linha());

        if (!itens.isEmpty()) {
            csv.append(linha("Itens vendidos")).append(linha("Item", "Quantidade", "Valor"));
            for (ItemVendidoDetalheDTO item : itens) {
                csv.append(linha(CsvFormatador.textoLivre(item.nome()), String.valueOf(item.quantidade()),
                        moeda(new BigDecimal(item.valor()))));
            }
            csv.append(linha());
        }

        csv.append(linha(CABECALHO_MOVIMENTACOES));
        for (LancamentoModel movimentacao : movimentacoes) {
            csv.append(movimentacao(movimentacao));
        }
        return csv.toString();
    }

    private String movimentacao(LancamentoModel m) {
        boolean venda = m.getTipo() == LancamentoTipo.VENDA;
        String canalOuCategoria = venda ? nome(m.getCanal() == null ? null : m.getCanal().getNome())
                : nome(m.getCategoria() == null ? null : m.getCategoria().getNome());
        String pagamentoOuOrigem = venda
                ? nome(m.getFormaPagamento() == null ? null : m.getFormaPagamento().getNome())
                : nome(m.getOrigemRecurso() == null ? null : m.getOrigemRecurso().getNome());
        boolean estornada = m.getEstornadoEm() != null;
        return linha(
                CsvFormatador.hora(m.getRegistradoEm(), fuso),
                venda ? "Venda" : "Saída",
                CsvFormatador.textoLivre(m.getDescricao()),
                canalOuCategoria,
                pagamentoOuOrigem,
                moeda(m.getValor()),
                estornada ? "Estornada" : "Válida",
                CsvFormatador.dataHoraEstorno(m.getEstornadoEm(), fuso));
    }

    private static String nome(String nome) {
        return nome == null ? "" : nome;
    }
}
