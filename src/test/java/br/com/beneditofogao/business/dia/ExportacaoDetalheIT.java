package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
 * Ponta a ponta de API de {@code GET /api/v1/dias/{diaId}/exportacao} (HU-011), com
 * PostgreSQL real: o exemplo do contrato, o estorno depois da meia-noite, o texto
 * livre protegido, as recusas em JSON e somente leitura. O bloco de itens vendidos
 * entra com a HU-018.
 */
class ExportacaoDetalheIT extends ExportacaoIntegrationTestBase {

    private static final String CAMINHO = "/api/v1/dias/{diaId}/exportacao";

    /** O corpo do exemplo do contrato, sem o bloco de itens vendidos. */
    static final String CENARIO_7 = BOM
            + "Resumo do dia" + CRLF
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
            + CRLF
            + "Horário;Tipo;Descrição;Canal ou categoria;Pagamento ou origem;Valor;Situação;Estornada em" + CRLF
            + "22:00;Saída;\"\";Sangria;Dinheiro da gaveta;30,00;Válida;" + CRLF
            + "21:30;Saída;\"Troco para o motoboy\";Pagamento de Motoboy;Dinheiro da gaveta;40,00;Válida;" + CRLF
            + "18:00;Venda;\"Venda do balcão\";WhatsApp/Balcão;Dinheiro;256,00;Válida;" + CRLF
            + "14:10;Venda;\"'=SOMA(A1)\";WhatsApp/Balcão;PIX;20,00;Estornada;11/03/2026 às 14:25" + CRLF
            + "12:00;Venda;\"Pedido 1, Ana; sem cebola\";iFood;Pago Online no App;64,00;Válida;" + CRLF;

    @Autowired
    RequestMappingHandlerMapping mapeamentos;

    @Test
    void exemploDoContratoComOsCabecalhosEOFormato() {
        Long dia = diaDoCenario7();

        ResponseEntity<byte[]> resposta = exportarDetalhe(dia);

        assertEquals(200, resposta.getStatusCode().value());
        MediaType tipo = resposta.getHeaders().getContentType();
        assertTrue(new MediaType("text", "csv").equalsTypeAndSubtype(tipo), String.valueOf(tipo));
        assertEquals(StandardCharsets.UTF_8, tipo.getCharset());
        assertEquals("attachment; filename=\"caixa-11-03-2026.csv\"",
                resposta.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION));
        assertArrayEquals(new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF},
                Arrays.copyOf(resposta.getBody(), 3));
        assertEquals(CENARIO_7, texto(resposta));
        // Sem pedidos, sem o bloco de itens vendidos; valor recebido e troco nunca aparecem.
        assertFalse(texto(resposta).contains("Itens vendidos"));
        assertFalse(texto(resposta).contains("300,00"));
        assertFalse(texto(resposta).contains("44,00"));
    }

    @Test
    void zerosAEsquerdaDevolvemOMesmoArquivo() {
        Long dia = diaDoCenario7();

        assertEquals(CENARIO_7, texto(exportarDetalhe("00" + dia)));
    }

    @Test
    void estornoDepoisDaMeiaNoiteLevaADataDeleEFicaForaDosTotais() {
        Long dia = diaEncerrado("2026-03-20", "18:00", "2026-03-21T01:30:00-03:00", null, null, null, null);
        venda(dia, "2026-03-20T19:00:00-03:00", "45.00", "TELEFONE", "CARTAO_CREDITO",
                "Cliente \"VIP\"; mesa 2", null);
        Long estornada = saida(dia, "2026-03-20T23:50:00-03:00", "12.00", "COMPRA_INSUMOS", "CONTA_PIX",
                "-gelo");
        estornadoEm(estornada, "2026-03-21T00:20:00-03:00");

        ResponseEntity<byte[]> resposta = exportarDetalhe(dia);

        assertEquals("attachment; filename=\"caixa-20-03-2026.csv\"",
                resposta.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION));
        List<String> linhas = linhas(resposta);
        assertEquals(List.of("Resumo do dia", "Data;20/03/2026", "Início;18:00", "Fechamento;01:30",
                "Troco que estava na gaveta;", "Entradas;45,00", "Despesas;0,00", "Sangrias;0,00",
                "Resultado do dia;45,00", "Esperado em gaveta;", "Contado em gaveta;", "Diferença;",
                "Situação;Sem conferência", "",
                "Horário;Tipo;Descrição;Canal ou categoria;Pagamento ou origem;Valor;Situação;Estornada em",
                "23:50;Saída;\"'-gelo\";Compra de Insumos;Conta/PIX;12,00;Estornada;21/03/2026 às 00:20",
                "19:00;Venda;\"Cliente \"\"VIP\"\"; mesa 2\";Telefone;Cartão de Crédito;45,00;Válida;"), linhas);
    }

    @Test
    void diaEncerradoPelaApiSemMovimentacaoDeSaida() {
        DiaDTO hoje = criarDiaAtual();
        registrarVenda(hoje.getId(), "10.00", "DINHEIRO", "50.00");
        encerrarConferindo(hoje.getId(), "60.00", "50.00");

        List<String> linhas = linhas(exportarDetalhe(hoje.getId()));

        assertEquals("Troco que estava na gaveta;50,00", linhas.get(4));
        assertEquals("Esperado em gaveta;60,00", linhas.get(9));
        assertEquals("Contado em gaveta;60,00", linhas.get(10));
        assertEquals("Diferença;0,00", linhas.get(11));
        assertEquals("Situação;Exato", linhas.get(12));
        assertEquals(16, linhas.size());
        assertTrue(linhas.get(15).matches("\\d{2}:\\d{2};Venda;\"\";WhatsApp/Balcão;Dinheiro;10,00;Válida;"),
                linhas.get(15));
        assertFalse(texto(exportarDetalhe(hoje.getId())).contains("40,00"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"999999", "+17", "-1", "%2017", "17%20", "%D9%A1%D9%A7", "abc",
        "99999999999999999999"})
    void diaInexistenteOuIdentificadorInvalidoResponde404EmJson(String diaId) {
        diaDoCenario7();

        ResponseEntity<Map> resposta = exportarDetalheComErro(diaId);

        assertEquals(404, resposta.getStatusCode().value(), diaId);
        assertTrue(MediaType.APPLICATION_JSON.isCompatibleWith(resposta.getHeaders().getContentType()));
        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, resposta.getBody().get("mensagem"));
        assertNull(resposta.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION));
    }

    @Test
    void diaEmAndamentoResponde422EmJson() {
        Long emAndamento = criarDiaAtual().getId();
        registrarVenda(emAndamento, "20.00", "PIX");

        ResponseEntity<Map> resposta = exportarDetalheComErro(emAndamento.toString());

        assertEquals(422, resposta.getStatusCode().value());
        assertTrue(MediaType.APPLICATION_JSON.isCompatibleWith(resposta.getHeaders().getContentType()));
        assertEquals(DiaMensagens.DIA_NAO_ENCERRADO, resposta.getBody().get("mensagem"));
        assertNull(resposta.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION));
        assertEquals("EM_ANDAMENTO", estadoDoDia(emAndamento));
    }

    @Test
    void oCaminhoSoExpoeOGet() {
        List<RequestMappingInfo> rotas = mapeamentos.getHandlerMethods().keySet().stream()
                .filter(info -> info.getPatternValues().contains(CAMINHO))
                .toList();

        assertEquals(1, rotas.size());
        assertEquals(Set.of(RequestMethod.GET), rotas.get(0).getMethodsCondition().getMethods());
    }

    @Test
    void escritaERecusadaELerNaoMudaNada() throws Exception {
        Long encerrado = diaDoCenario7();
        Long emAndamento = criarDiaAtual().getId();
        registrarVenda(emAndamento, "20.00", "DINHEIRO");
        List<Map<String, Object>> antes = fotografia();
        long dias = contarDias();

        List<String> identificadores = List.of(encerrado.toString(), emAndamento.toString(), "abc", "encerrados",
                "atual");
        for (int leitura = 0; leitura < 3; leitura++) {
            for (String diaId : identificadores) {
                int status = exportarDetalhe(diaId).getStatusCode().value();
                assertTrue(status == 200 || status == 404 || status == 422, diaId + " respondeu " + status);
            }
        }

        HttpClient cliente = HttpClient.newHttpClient();
        for (String diaId : identificadores) {
            String endereco = url("/api/v1/dias/" + diaId + "/exportacao");
            for (String metodo : List.of("POST", "PUT", "PATCH", "DELETE")) {
                HttpRequest pedido = HttpRequest.newBuilder(URI.create(endereco))
                        .header("Content-Type", "application/json")
                        .header("Cookie", cabecalhoCookieSessao())
                        .method(metodo, HttpRequest.BodyPublishers.ofString("{\"valorContado\":\"0\"}"))
                        .build();
                HttpResponse<String> resposta = cliente.send(pedido, HttpResponse.BodyHandlers.ofString());
                assertFalse(resposta.statusCode() >= 200 && resposta.statusCode() < 300, metodo + " " + endereco);
                assertEquals(405, resposta.statusCode(), metodo + " " + endereco);
                assertEquals("GET", resposta.headers().firstValue("Allow").orElse(""), metodo + " " + endereco);
            }
        }

        assertEquals(antes, fotografia());
        assertEquals(dias, contarDias());
        assertEquals("ENCERRADO", estadoDoDia(encerrado));
        assertEquals("EM_ANDAMENTO", estadoDoDia(emAndamento));
        assertEquals(CENARIO_7, texto(exportarDetalhe(encerrado)));
    }
}
