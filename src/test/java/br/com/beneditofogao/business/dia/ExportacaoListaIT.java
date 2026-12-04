package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Ponta a ponta de API de {@code GET /api/v1/dias/encerrados/exportacao} (HU-011),
 * com PostgreSQL real: cabeçalhos, formato, período, total, estornados fora dos
 * totais, recusas das datas e somente leitura.
 */
class ExportacaoListaIT extends ExportacaoIntegrationTestBase {

    private static final String CABECALHO = "Data;Início;Fechamento;Troco que estava na gaveta;Entradas;Despesas;"
            + "Sangrias;Resultado do dia;Esperado em gaveta;Contado em gaveta;Diferença;Situação";
    private static final String LINHA_ONZE =
            "11/03/2026;08:00;22:10;50,00;320,00;40,00;30,00;280,00;236,00;231,00;-5,00;Falta";
    private static final String LINHA_DEZ =
            "10/03/2026;08:05;21:45;0,00;150,00;56,00;0,00;94,00;94,00;94,00;0,00;Exato";

    @Autowired
    RequestMappingHandlerMapping mapeamentos;

    @Test
    void exemploDoContratoComOsCabecalhosEOFormato() {
        diaDez();
        diaDoCenario7();

        ResponseEntity<byte[]> resposta = exportarLista("?dataInicial=2026-03-10&dataFinal=2026-03-11");

        assertEquals(200, resposta.getStatusCode().value());
        MediaType tipo = resposta.getHeaders().getContentType();
        assertTrue(new MediaType("text", "csv").equalsTypeAndSubtype(tipo), String.valueOf(tipo));
        assertEquals(StandardCharsets.UTF_8, tipo.getCharset());
        assertEquals("attachment; filename=\"caixas-bendito-fogao.csv\"",
                resposta.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION));
        byte[] corpo = resposta.getBody();
        assertArrayEquals(new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF}, Arrays.copyOf(corpo, 3));
        assertEquals(BOM + CABECALHO + CRLF
                + LINHA_ONZE + CRLF
                + LINHA_DEZ + CRLF
                + "Total do período (2 dias);;;;470,00;96,00;30,00;374,00;;;;" + CRLF, texto(resposta));
    }

    @Test
    void valorRecebidoETrocoDaVendaNuncaAparecem() {
        diaDoCenario7();

        String corpo = texto(exportarLista(""));

        assertFalse(corpo.contains("300,00"), corpo);
        assertFalse(corpo.contains("44,00"), corpo);
    }

    @Test
    void periodoComAsPontasIncluidasEOrdemDecrescente() {
        Long d9 = diaEncerrado("2026-03-09", "08:00", "2026-03-09T20:30:00-03:00", null, null, null, null);
        venda(d9, "2026-03-09T10:00:00-03:00", "100.00", "TELEFONE", "PIX", null, null);
        diaDez();
        diaDoCenario7();
        Long d12 = diaEncerrado("2026-03-12", "09:00", "2026-03-12T21:00:00-03:00", "0.00", "10.00", "12.00",
                "2.00");
        venda(d12, "2026-03-12T10:00:00-03:00", "10.00", "TELEFONE", "DINHEIRO", null, null);

        List<String> linhas = linhas(exportarLista("?dataInicial=2026-03-10&dataFinal=2026-03-11"));
        assertEquals(List.of(CABECALHO, LINHA_ONZE, LINHA_DEZ,
                "Total do período (2 dias);;;;470,00;96,00;30,00;374,00;;;;"), linhas);

        List<String> todas = linhas(exportarLista(""));
        assertEquals(6, todas.size());
        assertTrue(todas.get(1).startsWith("12/03/2026;09:00;21:00;0,00;10,00;0,00;0,00;10,00;10,00;12,00;2,00;Sobra"));
        assertEquals(LINHA_ONZE, todas.get(2));
        assertEquals(LINHA_DEZ, todas.get(3));
        assertEquals("09/03/2026;08:00;20:30;;100,00;0,00;0,00;100,00;;;;Sem conferência", todas.get(4));
        assertEquals("Total do período (4 dias);;;;580,00;96,00;30,00;484,00;;;;", todas.get(5));

        assertEquals(List.of(CABECALHO,
                "09/03/2026;08:00;20:30;;100,00;0,00;0,00;100,00;;;;Sem conferência",
                "Total do período (1 dia);;;;100,00;0,00;0,00;100,00;;;;"),
                linhas(exportarLista("?dataFinal=2026-03-09")));
        assertEquals(3, linhas(exportarLista("?dataInicial=2026-03-12")).size());
    }

    @Test
    void totalIgualASomaDasLinhas() {
        diaDez();
        diaDoCenario7();

        List<String> linhas = linhas(exportarLista(""));
        String[] total = linhas.get(linhas.size() - 1).split(";", -1);
        for (int coluna = 4; coluna <= 7; coluna++) {
            java.math.BigDecimal soma = java.math.BigDecimal.ZERO;
            for (String linha : linhas.subList(1, linhas.size() - 1)) {
                soma = soma.add(new java.math.BigDecimal(linha.split(";", -1)[coluna].replace(',', '.')));
            }
            assertEquals(soma.setScale(2).toPlainString().replace('.', ','), total[coluna]);
        }
    }

    @Test
    void diaEmAndamentoFicaFora() {
        diaDez();
        DiaDTO atual = criarDiaAtual();
        registrarVenda(atual.getId(), "500.00", "DINHEIRO");

        List<String> linhas = linhas(exportarLista(""));

        assertEquals(List.of(CABECALHO, LINHA_DEZ, "Total do período (1 dia);;;;150,00;56,00;0,00;94,00;;;;"),
                linhas);
    }

    @Test
    void periodoVazioEPeriodoInvertidoTemSoOCabecalhoEOTotalZerado() {
        diaDez();
        String vazio = "Total do período (0 dias);;;;0,00;0,00;0,00;0,00;;;;";

        assertEquals(List.of(CABECALHO, vazio), linhas(exportarLista("?dataInicial=2027-01-01")));
        assertEquals(List.of(CABECALHO, vazio),
                linhas(exportarLista("?dataInicial=2026-03-11&dataFinal=2026-03-09")));
    }

    @Test
    void semNenhumDiaEncerradoOCaminhoLiteralNuncaEDiaNaoEncontrado() {
        ResponseEntity<byte[]> resposta = exportarLista("");

        assertEquals(200, resposta.getStatusCode().value());
        assertFalse(texto(resposta).contains(DiaMensagens.DIA_NAO_ENCONTRADO));
        assertEquals(List.of(CABECALHO, "Total do período (0 dias);;;;0,00;0,00;0,00;0,00;;;;"),
                linhas(resposta));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-13-01", "2026-02-30", "01/03/2026", "texto"})
    void dataInicialInvalidaResponde400EmJson(String data) {
        ResponseEntity<Map> resposta = exportarListaComErro("?dataInicial=" + data + "&dataFinal=2026-03-31");

        assertEquals(400, resposta.getStatusCode().value());
        assertTrue(MediaType.APPLICATION_JSON.isCompatibleWith(resposta.getHeaders().getContentType()));
        assertEquals("[dataInicial] Informe a data inicial no formato AAAA-MM-DD.",
                resposta.getBody().get("message"));
        assertEquals(null, resposta.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-13-01", "2026-02-30", "01/03/2026", "texto"})
    void dataFinalInvalidaResponde400EmJson(String data) {
        ResponseEntity<Map> resposta = exportarListaComErro("?dataInicial=2026-03-01&dataFinal=" + data);

        assertEquals(400, resposta.getStatusCode().value());
        assertEquals("[dataFinal] Informe a data final no formato AAAA-MM-DD.",
                resposta.getBody().get("message"));
    }

    @Test
    void oCaminhoSoExpoeOGet() {
        List<RequestMappingInfo> rotas = mapeamentos.getHandlerMethods().keySet().stream()
                .filter(info -> info.getPatternValues().contains(EXPORTACAO_LISTA))
                .toList();

        assertEquals(1, rotas.size());
        assertEquals(Set.of(RequestMethod.GET), rotas.get(0).getMethodsCondition().getMethods());
    }

    @Test
    void escritaERecusadaSemMudarNada() throws Exception {
        diaDez();
        diaDoCenario7();
        Long emAndamento = criarDiaAtual().getId();
        registrarVenda(emAndamento, "20.00", "DINHEIRO");
        List<Map<String, Object>> antes = fotografia();

        HttpClient cliente = HttpClient.newHttpClient();
        for (String metodo : List.of("POST", "PUT", "PATCH", "DELETE")) {
            HttpRequest pedido = HttpRequest.newBuilder(URI.create(url(EXPORTACAO_LISTA)))
                    .header("Content-Type", "application/json")
                    .header("Cookie", cabecalhoCookieSessao())
                    .method(metodo, HttpRequest.BodyPublishers.ofString("{}"))
                    .build();
            HttpResponse<String> resposta = cliente.send(pedido, HttpResponse.BodyHandlers.ofString());
            assertFalse(resposta.statusCode() >= 200 && resposta.statusCode() < 300, metodo);
            assertEquals(405, resposta.statusCode(), metodo);
            assertNotEquals("", resposta.headers().firstValue("Allow").orElse(""), metodo);
        }
        for (int leitura = 0; leitura < 3; leitura++) {
            assertEquals(200, exportarLista("").getStatusCode().value());
        }

        assertEquals(antes, fotografia());
        assertEquals("EM_ANDAMENTO", estadoDoDia(emAndamento));
    }
}
