package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.com.beneditofogao.business.lancamento.CanalVenda;
import br.com.beneditofogao.business.lancamento.CategoriaSaida;
import br.com.beneditofogao.business.lancamento.FormaPagamento;
import br.com.beneditofogao.business.lancamento.LancamentoModel;
import br.com.beneditofogao.business.lancamento.LancamentoTipo;
import br.com.beneditofogao.business.lancamento.OrigemRecurso;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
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

    // Detalhe de um dia (montarDetalhe).

    private static final String CABECALHO_MOVIMENTACOES =
            "Horário;Tipo;Descrição;Canal ou categoria;Pagamento ou origem;Valor;Situação;Estornada em";

    private static DiaModel diaOnze() {
        DiaModel dia = new DiaModel();
        dia.setId(17L);
        dia.setDataInicio(LocalDate.of(2026, 3, 11));
        dia.setHoraInicio(LocalTime.of(8, 0));
        dia.setEstado(EstadoDia.ENCERRADO);
        dia.setEncerradoEm(OffsetDateTime.parse("2026-03-12T01:10:00Z"));
        return dia;
    }

    private static ResumoDiaTotais totais(String entradas, String despesas, String sangrias) {
        return new ResumoDiaTotais(BigDecimal.ZERO, Map.of(), v(entradas), v(despesas), v(sangrias),
                BigDecimal.ZERO);
    }

    private static LancamentoModel venda(String registradoEm, String valor, CanalVenda canal, FormaPagamento forma,
                                         String descricao, String estornadoEm) {
        LancamentoModel m = new LancamentoModel();
        m.setTipo(LancamentoTipo.VENDA);
        m.setValor(v(valor));
        m.setCanal(canal);
        m.setFormaPagamento(forma);
        m.setDescricao(descricao);
        m.setRegistradoEm(OffsetDateTime.parse(registradoEm));
        m.setEstornadoEm(estornadoEm == null ? null : OffsetDateTime.parse(estornadoEm));
        return m;
    }

    private static LancamentoModel saida(String registradoEm, String valor, CategoriaSaida categoria,
                                         OrigemRecurso origem, String descricao) {
        LancamentoModel m = new LancamentoModel();
        m.setTipo(LancamentoTipo.SAIDA);
        m.setValor(v(valor));
        m.setCategoria(categoria);
        m.setOrigemRecurso(origem);
        m.setDescricao(descricao);
        m.setRegistradoEm(OffsetDateTime.parse(registradoEm));
        return m;
    }

    private static List<LancamentoModel> movimentacoesDoCenario7() {
        return List.of(
                saida("2026-03-11T22:00:00-03:00", "30.00", CategoriaSaida.SANGRIA, OrigemRecurso.GAVETA, null),
                saida("2026-03-11T21:30:00-03:00", "40.00", CategoriaSaida.PAGAMENTO_MOTOBOY, OrigemRecurso.GAVETA,
                        "Troco para o motoboy"),
                venda("2026-03-11T18:00:00-03:00", "256.00", CanalVenda.WHATSAPP_BALCAO, FormaPagamento.DINHEIRO,
                        "Venda do balcão", null),
                venda("2026-03-11T14:10:00-03:00", "20.00", CanalVenda.WHATSAPP_BALCAO, FormaPagamento.PIX,
                        "=SOMA(A1)", "2026-03-11T17:25:00Z"),
                venda("2026-03-11T12:00:00-03:00", "64.00", CanalVenda.IFOOD, FormaPagamento.PAGO_ONLINE_APP,
                        "Pedido 1, Ana; sem cebola", null));
    }

    private static final String RESUMO_DO_CENARIO_7 = "Resumo do dia" + CRLF
            + "Data;11/03/2026" + CRLF
            + "Início;08:00" + CRLF
            + "Fechamento;22:10" + CRLF
            + "Troco que estava na gaveta;50,00" + CRLF
            + "Entradas;320,00" + CRLF
            + "Despesas;40,00" + CRLF
            + "Sangrias;30,00" + CRLF
            + "Resultado do dia;280,00" + CRLF
            + "Esperado em gaveta;236,00" + CRLF
            + "Contado em gaveta;231,00" + CRLF
            + "Diferença;-5,00" + CRLF
            + "Situação;Falta" + CRLF
            + CRLF;

    private static final String MOVIMENTACOES_DO_CENARIO_7 = CABECALHO_MOVIMENTACOES + CRLF
            + "22:00;Saída;\"\";Sangria;Dinheiro da gaveta;30,00;Válida;" + CRLF
            + "21:30;Saída;\"Troco para o motoboy\";Pagamento de Motoboy;Dinheiro da gaveta;40,00;Válida;" + CRLF
            + "18:00;Venda;\"Venda do balcão\";WhatsApp/Balcão;Dinheiro;256,00;Válida;" + CRLF
            + "14:10;Venda;\"'=SOMA(A1)\";WhatsApp/Balcão;PIX;20,00;Estornada;11/03/2026 às 14:25" + CRLF
            + "12:00;Venda;\"Pedido 1, Ana; sem cebola\";iFood;Pago Online no App;64,00;Válida;" + CRLF;

    @Test
    void detalheDoExemploDoContratoSemItensVendidos() {
        String csv = mapper.montarDetalhe(diaOnze(), totais("320.00", "40.00", "30.00"),
                new FechamentoValores(v("50.00"), v("236.00"), v("231.00"), v("-5.00")), List.of(),
                movimentacoesDoCenario7());

        assertEquals(BOM + RESUMO_DO_CENARIO_7 + MOVIMENTACOES_DO_CENARIO_7, csv);
    }

    @Test
    void detalheComItensVendidosEntreOResumoEAsMovimentacoes() {
        List<ItemVendidoDetalheDTO> itens = List.of(new ItemVendidoDetalheDTO("Marmita grande", 2, "56.00"),
                new ItemVendidoDetalheDTO("=Suco", 1, "8.00"));

        String csv = mapper.montarDetalhe(diaOnze(), totais("320.00", "40.00", "30.00"),
                new FechamentoValores(v("50.00"), v("236.00"), v("231.00"), v("-5.00")), itens,
                movimentacoesDoCenario7());

        assertEquals(BOM + RESUMO_DO_CENARIO_7
                + "Itens vendidos" + CRLF
                + "Item;Quantidade;Valor" + CRLF
                + "\"Marmita grande\";2;56,00" + CRLF
                + "\"'=Suco\";1;8,00" + CRLF
                + CRLF
                + MOVIMENTACOES_DO_CENARIO_7, csv);
    }

    @Test
    void blocoDeItensVendidosNaOrdemDaRelacaoComONomeProtegido() {
        List<ItemVendidoDetalheDTO> itens = List.of(
                new ItemVendidoDetalheDTO("Marmita grande", 3, "84.00"),
                new ItemVendidoDetalheDTO("açaí", 1, "12.00"),
                new ItemVendidoDetalheDTO("Acerola; \"gelada\"", 1, "7.50"),
                new ItemVendidoDetalheDTO("+Suco", 1, "8.00"));

        String csv = mapper.montarDetalhe(diaOnze(), totais("320.00", "40.00", "30.00"),
                new FechamentoValores(v("50.00"), v("236.00"), v("231.00"), v("-5.00")), itens,
                movimentacoesDoCenario7());

        assertEquals(BOM + RESUMO_DO_CENARIO_7
                + "Itens vendidos" + CRLF
                + "Item;Quantidade;Valor" + CRLF
                + "\"Marmita grande\";3;84,00" + CRLF
                + "\"açaí\";1;12,00" + CRLF
                + "\"Acerola; \"\"gelada\"\"\";1;7,50" + CRLF
                + "\"'+Suco\";1;8,00" + CRLF
                + CRLF
                + MOVIMENTACOES_DO_CENARIO_7, csv);
    }

    @Test
    void detalheDeDiaSemConferenciaTemOsValoresDoFechamentoVazios() {
        String csv = mapper.montarDetalhe(diaOnze(), totais("100.00", "120.50", "0.00"),
                FechamentoValores.semConferencia(), List.of(), List.of());

        assertEquals(BOM + "Resumo do dia" + CRLF
                + "Data;11/03/2026" + CRLF
                + "Início;08:00" + CRLF
                + "Fechamento;22:10" + CRLF
                + "Troco que estava na gaveta;" + CRLF
                + "Entradas;100,00" + CRLF
                + "Despesas;120,50" + CRLF
                + "Sangrias;0,00" + CRLF
                + "Resultado do dia;-20,50" + CRLF
                + "Esperado em gaveta;" + CRLF
                + "Contado em gaveta;" + CRLF
                + "Diferença;" + CRLF
                + "Situação;Sem conferência" + CRLF
                + CRLF
                + CABECALHO_MOVIMENTACOES + CRLF, csv);
    }

    @Test
    void movimentacoesComTodosOsNomesMostradosNaOrdemRecebida() {
        List<LancamentoModel> movimentacoes = List.of(
                venda("2026-03-11T09:00:00-03:00", "1.00", CanalVenda.TELEFONE, FormaPagamento.CARTAO_CREDITO,
                        "\"aspas\"", null),
                venda("2026-03-11T10:00:00-03:00", "1234.50", CanalVenda.APP_PROPRIO,
                        FormaPagamento.CARTAO_DEBITO, "", null),
                venda("2026-03-11T08:00:00-03:00", "2.00", CanalVenda.RAPPI_OUTROS, FormaPagamento.VOUCHER_VR,
                        "-desconto", "2026-03-12T00:05:00-03:00"),
                saida("2026-03-11T11:00:00-03:00", "3.00", CategoriaSaida.COMPRA_INSUMOS, OrigemRecurso.CONTA_PIX,
                        "+frete"),
                saida("2026-03-11T12:00:00-03:00", "4.00", CategoriaSaida.COMPRA_EMERGENCIAL, OrigemRecurso.GAVETA,
                        "@gás"),
                saida("2026-03-11T13:00:00-03:00", "5.00", CategoriaSaida.OUTRAS_DESPESAS, OrigemRecurso.GAVETA,
                        "linha 1\nlinha 2"));

        String csv = mapper.montarDetalhe(diaOnze(), totais("0", "0", "0"), FechamentoValores.semConferencia(),
                List.of(), movimentacoes);

        String movimentos = csv.substring(csv.indexOf(CABECALHO_MOVIMENTACOES));
        assertEquals(CABECALHO_MOVIMENTACOES + CRLF
                + "09:00;Venda;\"\"\"aspas\"\"\";Telefone;Cartão de Crédito;1,00;Válida;" + CRLF
                + "10:00;Venda;\"\";App Próprio;Cartão de Débito;1234,50;Válida;" + CRLF
                + "08:00;Venda;\"'-desconto\";Rappi/Outros;Voucher/VR;2,00;Estornada;12/03/2026 às 00:05" + CRLF
                + "11:00;Saída;\"'+frete\";Compra de Insumos;Conta/PIX;3,00;Válida;" + CRLF
                + "12:00;Saída;\"'@gás\";Compra Emergencial;Dinheiro da gaveta;4,00;Válida;" + CRLF
                + "13:00;Saída;\"linha 1\nlinha 2\";Outras Despesas;Dinheiro da gaveta;5,00;Válida;" + CRLF,
                movimentos);
    }
}
