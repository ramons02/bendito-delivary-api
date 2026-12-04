package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.pedido.PedidoDTO;
import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Aceite de ponta a ponta da HU-019 pela API real: o resultado do dia no resumo
 * (HU-006), os totais do período no histórico (HU-009) e a linha de total do CSV da
 * lista (HU-011), com sangria fora do resultado e venda estornada e venda de pedido
 * cancelado fora de todo total. A massa é a do modelo de dados da spec 019: os dias
 * B e C nascem e são encerrados pelas rotas reais, com a data de hoje; o dia A é
 * inserido no banco com data de início dez dias antes.
 */
class ResultadoTotaisAceiteIT extends ExportacaoIntegrationTestBase {

    private static final String CARDAPIO = "/api/v1/itens-cardapio";

    @Override
    protected void limparTabelas() {
        jdbc.execute("DELETE FROM item_pedido");
        jdbc.execute("DELETE FROM pedido");
        super.limparTabelas();
        jdbc.execute("DELETE FROM item_cardapio");
    }

    // ---------------------------------------------------------------- Fase 1: resumo do dia

    @Test
    void resultadoDoDiaComSangriaEstornoEPedidoCancelado() {
        Long itemId = criarItemDoCardapio();

        Long diaB = montarDiaB(itemId);

        Map<String, Object> resumo = lerResumo(diaB);
        assertValor("100.00", resumo.get("totalEntradas"));
        assertValor("30.00", resumo.get("despesas"));
        assertValor("20.00", resumo.get("sangrias"));
        assertValor("70.00", resumo.get("resultado"));
        assertValor("50.00", resumo.get("dinheiroEmGaveta"));
        assertEquals(false, resumo.get("resultadoNegativo"));
        assertSemCustoNemLucro(resumo);
    }

    @Test
    void resultadoNegativoDoDiaSeguinte() {
        Long itemId = criarItemDoCardapio();
        Long diaB = montarDiaB(itemId);
        encerrarConferindo(diaB, "50.00", null);

        Long diaC = montarDiaC();

        Map<String, Object> resumo = lerResumo(diaC);
        assertValor("50.00", resumo.get("totalEntradas"));
        assertValor("130.00", resumo.get("despesas"));
        assertValor("0.00", resumo.get("sangrias"));
        assertValor("-80.00", resumo.get("resultado"));
        assertEquals(true, resumo.get("resultadoNegativo"));
        assertValor("0.00", resumo.get("dinheiroEmGaveta"));
        assertSemCustoNemLucro(resumo);

        Map<String, Object> resumoB = lerResumo(diaB);
        assertEquals("ENCERRADO", resumoB.get("estado"));
        assertValor("70.00", resumoB.get("resultado"));
        assertEquals(false, resumoB.get("resultadoNegativo"));
    }

    // ---------------------------------------------------------------- Fase 2: totais do período

    @Test
    void totaisDoPeriodoSomamSoOsDiasEncerradosDoPeriodo() {
        Massa massa = montarMassa();

        HistoricoDTO hoje = historico(periodo(massa.hoje(), massa.hoje()));
        assertTotais(hoje, 2, "150.00", "160.00", "20.00", "-10.00");
        List<Long> idsHoje = hoje.itens().stream().map(HistoricoItemDTO::id).toList();
        assertEquals(List.of(massa.diaC(), massa.diaB()), idsHoje);
        assertFalse(idsHoje.contains(massa.diaA()));
        HistoricoItemDTO itemB = hoje.itens().get(1);
        assertEquals(5, itemB.totalLancamentos());
        assertValor("100.00", itemB.totalEntradas());
        assertValor("70.00", itemB.resultado());

        HistoricoDTO diaA = historico(periodo(massa.diaAData(), massa.diaAData()));
        assertTotais(diaA, 1, "500.00", "0.00", "0.00", "500.00");
        assertEquals(List.of(massa.diaA()), diaA.itens().stream().map(HistoricoItemDTO::id).toList());

        HistoricoDTO todos = historico("");
        assertTotais(todos, 3, "650.00", "160.00", "20.00", "490.00");

        assertSemCustoNemLucro(historicoComoMapa(periodo(massa.hoje(), massa.hoje())));
        assertSemCustoNemLucro(historicoComoMapa(""));
    }

    @Test
    void diaEmAndamentoComLancamentosNaoMudaOsTotais() {
        Massa massa = montarMassa();
        Long emAndamento = criarDiaAtual().getId();
        assertEquals(201, registrarVenda(emAndamento, "999.00", "PIX").getStatusCode().value());
        assertEquals(201, registrarSaida(emAndamento, "77.00", "OUTRAS_DESPESAS", "GAVETA")
                .getStatusCode().value());
        assertEquals(201, registrarSaida(emAndamento, "11.00", "SANGRIA", "GAVETA").getStatusCode().value());

        HistoricoDTO hoje = historico(periodo(massa.hoje(), massa.hoje()));
        assertTotais(hoje, 2, "150.00", "160.00", "20.00", "-10.00");
        assertFalse(hoje.itens().stream().map(HistoricoItemDTO::id).toList().contains(emAndamento));
        assertTotais(historico(periodo(massa.diaAData(), massa.diaAData())), 1, "500.00", "0.00", "0.00",
                "500.00");
        assertTotais(historico(""), 3, "650.00", "160.00", "20.00", "490.00");

        assertEquals("Total do período (2 dias);;;;150,00;160,00;20,00;-10,00;;;;",
                ultimaLinha(periodo(massa.hoje(), massa.hoje())));
        assertEquals("Total do período (3 dias);;;;650,00;160,00;20,00;490,00;;;;", ultimaLinha(""));
    }

    // ---------------------------------------------------------------- Fase 3: CSV da lista

    @Test
    void linhaDeTotalDoCsvBateComOsTotaisDoHistorico() {
        Massa massa = montarMassa();

        String hoje = periodo(massa.hoje(), massa.hoje());
        String diaA = periodo(massa.diaAData(), massa.diaAData());

        assertEquals("Total do período (2 dias);;;;150,00;160,00;20,00;-10,00;;;;", ultimaLinha(hoje));
        assertEquals("Total do período (1 dia);;;;500,00;0,00;0,00;500,00;;;;", ultimaLinha(diaA));
        assertEquals("Total do período (3 dias);;;;650,00;160,00;20,00;490,00;;;;", ultimaLinha(""));

        for (String consulta : List.of(hoje, diaA, "")) {
            assertCsvIgualAoHistorico(consulta);
        }
    }

    // ---------------------------------------------------------------- Massa

    private record Massa(String hoje, String diaAData, Long diaA, Long diaB, Long diaC) {
    }

    /** Dias B e C pelas rotas reais, encerrados exatos, e dia A inserido com data de início dez dias antes. */
    private Massa montarMassa() {
        Long itemId = criarItemDoCardapio();
        Long diaB = montarDiaB(itemId);
        assertEquals("50.00", encerrarConferindo(diaB, "50.00", null));
        Long diaC = montarDiaC();
        assertEquals("0.00", encerrarConferindo(diaC, "0.00", null));

        String hoje = historico("").hoje();
        String dataA = LocalDate.parse(hoje).minusDays(10).toString();
        Long diaA = diaEncerrado(dataA, "08:00", dataA + "T22:00:00-03:00", "0.00", "0.00", "0.00", "0.00");
        venda(diaA, dataA + "T12:00:00-03:00", "500.00", "WHATSAPP_BALCAO", "PIX", null, null);
        return new Massa(hoje, dataA, diaA, diaB, diaC);
    }

    /**
     * Dia B: venda de 100,00 em dinheiro, Pagamento de Motoboy de 30,00 pela gaveta,
     * Sangria de 20,00, venda de 40,00 em PIX estornada e pedido de 28,00 em PIX com a
     * venda ligada estornada. Confere o resumo a cada passo (cenários 1 e 3).
     */
    private Long montarDiaB(Long itemId) {
        Long dia = criarDiaAtual().getId();

        assertEquals(201, registrarVenda(dia, "100.00", "DINHEIRO").getStatusCode().value());
        assertEquals(201, registrarSaida(dia, "30.00", "PAGAMENTO_MOTOBOY", "GAVETA").getStatusCode().value());
        Map<String, Object> resumo = lerResumo(dia);
        assertValor("100.00", resumo.get("totalEntradas"));
        assertValor("30.00", resumo.get("despesas"));
        assertValor("0.00", resumo.get("sangrias"));
        assertValor("70.00", resumo.get("resultado"));
        assertEquals(false, resumo.get("resultadoNegativo"));

        assertEquals(201, registrarSaida(dia, "20.00", "SANGRIA", "GAVETA").getStatusCode().value());
        resumo = lerResumo(dia);
        assertValor("70.00", resumo.get("resultado"));
        assertValor("30.00", resumo.get("despesas"));
        assertValor("20.00", resumo.get("sangrias"));
        assertValor("50.00", resumo.get("dinheiroEmGaveta"));
        assertEquals(false, resumo.get("resultadoNegativo"));

        ResponseEntity<Map> vendaPix = registrarVenda(dia, "40.00", "PIX");
        assertEquals(201, vendaPix.getStatusCode().value());
        assertValor("110.00", lerResumo(dia).get("resultado"));
        assertEquals(200, estornar(dia, idDe(vendaPix)).getStatusCode().value());
        resumo = lerResumo(dia);
        assertValor("70.00", resumo.get("resultado"));
        assertEquals(false, resumo.get("resultadoNegativo"));

        PedidoDTO pedido = registrarPedido(dia, itemId);
        assertValor("98.00", lerResumo(dia).get("resultado"));
        assertEquals(200, estornar(dia, pedido.getLancamentoId()).getStatusCode().value());
        resumo = lerResumo(dia);
        assertValor("100.00", resumo.get("totalEntradas"));
        assertValor("70.00", resumo.get("resultado"));
        assertEquals(false, resumo.get("resultadoNegativo"));
        assertSemCustoNemLucro(resumo);
        return dia;
    }

    /** Dia C, o dia novo depois do encerramento do B: venda de 50,00 em PIX e Compra de Insumos de 130,00 por Conta/PIX. */
    private Long montarDiaC() {
        Long dia = criarDiaAtual().getId();
        Map<String, Object> vazio = lerResumo(dia);
        assertValor("0.00", vazio.get("resultado"));
        assertEquals(false, vazio.get("resultadoNegativo"));

        assertEquals(201, registrarVenda(dia, "50.00", "PIX").getStatusCode().value());
        assertEquals(201, registrarSaida(dia, "130.00", "COMPRA_INSUMOS", "CONTA_PIX").getStatusCode().value());
        Map<String, Object> resumo = lerResumo(dia);
        assertValor("-80.00", resumo.get("resultado"));
        assertEquals(true, resumo.get("resultadoNegativo"));
        assertValor("0.00", resumo.get("dinheiroEmGaveta"));
        return dia;
    }

    /** Item ativo de R$ 28,00 criado pela rota do cardápio (HU-014). */
    private Long criarItemDoCardapio() {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("nome", "Marmita grande");
        corpo.put("preco", "28.00");
        ResponseEntity<Map> criado = restTemplate.postForEntity(url(CARDAPIO), corpo, Map.class);
        assertEquals(201, criado.getStatusCode().value(), String.valueOf(criado.getBody()));
        return idDe(criado);
    }

    /** Pedido de um item de R$ 28,00 em PIX pela rota da HU-015; a resposta traz a venda ligada. */
    private PedidoDTO registrarPedido(Long diaId, Long itemId) {
        Map<String, Object> linha = new LinkedHashMap<>();
        linha.put("itemCardapioId", itemId);
        linha.put("quantidade", 1);
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("cliente", "Maria");
        corpo.put("canal", "IFOOD");
        corpo.put("formaPagamento", "PIX");
        corpo.put("total", "28.00");
        corpo.put("itens", List.of(linha));
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<PedidoDTO> resposta = restTemplate.postForEntity(url("/api/v1/dias/" + diaId + "/pedidos"),
                new HttpEntity<>(corpo, cabecalhos), PedidoDTO.class);
        assertEquals(201, resposta.getStatusCode().value());
        assertValor("28.00", resposta.getBody().getTotal());
        assertTrue(resposta.getBody().getLancamentoId() != null);
        return resposta.getBody();
    }

    // ---------------------------------------------------------------- Leituras

    private Map<String, Object> lerResumo(Long diaId) {
        ResponseEntity<Map> resposta = restTemplate.getForEntity(url("/api/v1/dias/" + diaId + "/resumo"),
                Map.class);
        assertEquals(200, resposta.getStatusCode().value());
        return resposta.getBody();
    }

    private HistoricoDTO historico(String consulta) {
        ResponseEntity<HistoricoDTO> resposta = restTemplate.getForEntity(URI.create(url(ENCERRADOS) + consulta),
                HistoricoDTO.class);
        assertEquals(200, resposta.getStatusCode().value());
        return resposta.getBody();
    }

    private Map<String, Object> historicoComoMapa(String consulta) {
        ResponseEntity<Map> resposta = restTemplate.getForEntity(URI.create(url(ENCERRADOS) + consulta), Map.class);
        assertEquals(200, resposta.getStatusCode().value());
        return resposta.getBody();
    }

    private String ultimaLinha(String consulta) {
        ResponseEntity<byte[]> resposta = exportarLista(consulta);
        assertEquals(200, resposta.getStatusCode().value());
        List<String> linhas = linhas(resposta);
        return linhas.get(linhas.size() - 1);
    }

    private static String periodo(String dataInicial, String dataFinal) {
        return "?dataInicial=" + dataInicial + "&dataFinal=" + dataFinal;
    }

    // ---------------------------------------------------------------- Conferências

    private void assertCsvIgualAoHistorico(String consulta) {
        TotaisPeriodoDTO totais = historico(consulta).totais();
        String[] colunas = ultimaLinha(consulta).split(";", -1);
        String dias = totais.quantidadeDias() == 1 ? "1 dia" : totais.quantidadeDias() + " dias";
        assertEquals("Total do período (" + dias + ")", colunas[0]);
        assertValor(totais.totalEntradas(), decimalDoCsv(colunas[4]));
        assertValor(totais.totalDespesas(), decimalDoCsv(colunas[5]));
        assertValor(totais.totalSangrias(), decimalDoCsv(colunas[6]));
        assertValor(totais.resultado(), decimalDoCsv(colunas[7]));
    }

    private static String decimalDoCsv(String valor) {
        return valor.replace(".", "").replace(',', '.');
    }

    private static void assertTotais(HistoricoDTO historico, int dias, String entradas, String despesas,
                                     String sangrias, String resultado) {
        TotaisPeriodoDTO totais = historico.totais();
        assertEquals(dias, totais.quantidadeDias());
        assertEquals(dias, historico.itens().size());
        assertValor(entradas, totais.totalEntradas());
        assertValor(despesas, totais.totalDespesas());
        assertValor(sangrias, totais.totalSangrias());
        assertValor(resultado, totais.resultado());
    }

    /** Compara por valor decimal, não por texto. */
    private static void assertValor(String esperado, Object recebido) {
        assertTrue(recebido instanceof String, "valor decimal deve vir como texto: " + recebido);
        assertEquals(0, new BigDecimal(esperado).compareTo(new BigDecimal((String) recebido)),
                "esperado " + esperado + ", recebido " + recebido);
    }

    /** Nenhuma chave, em qualquer nível da resposta, fala de custo ou de lucro. */
    private static void assertSemCustoNemLucro(Object no) {
        if (no instanceof Map<?, ?> mapa) {
            for (Map.Entry<?, ?> entrada : mapa.entrySet()) {
                String chave = String.valueOf(entrada.getKey()).toLowerCase();
                assertFalse(chave.contains("custo") || chave.contains("lucro"), "chave proibida: " + chave);
                assertSemCustoNemLucro(entrada.getValue());
            }
        } else if (no instanceof List<?> lista) {
            lista.forEach(ResultadoTotaisAceiteIT::assertSemCustoNemLucro);
        }
    }
}
