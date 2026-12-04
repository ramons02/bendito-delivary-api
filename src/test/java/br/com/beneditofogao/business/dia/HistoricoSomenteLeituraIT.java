package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * O histórico é somente leitura (HU-009): as tentativas de escrita em
 * {@code /api/v1/dias/encerrados} são recusadas sem efeito, e listar, com ou sem
 * filtro, não cria, não encerra e não altera nada.
 */
class HistoricoSomenteLeituraIT extends DiaIntegrationTestBase {

    @Autowired
    RequestMappingHandlerMapping mapeamentos;

    private List<Map<String, Object>> fotografia() {
        return jdbc.queryForList("""
                SELECT 'dia' AS tabela, id, estado AS a, encerrado_em::text AS b, ativo::text AS c,
                       diferenca::text AS d
                FROM dia
                UNION ALL
                SELECT 'lancamento', id, valor::text, tipo, ativo::text, estornado_em::text FROM lancamento
                ORDER BY 1, 2
                """);
    }

    private HttpResponse<String> enviar(HttpClient cliente, String endereco, String metodo) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(endereco))
                .header("Content-Type", "application/json")
                .header("Cookie", cabecalhoCookieSessao())
                .method(metodo, HttpRequest.BodyPublishers.ofString("{\"dataInicial\":\"2026-11-29\"}"))
                .build();
        return cliente.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void oCaminhoDoHistoricoSoExpoeOGet() {
        List<RequestMappingInfo> rotas = mapeamentos.getHandlerMethods().keySet().stream()
                .filter(info -> info.getPatternValues().contains("/api/v1/dias/encerrados"))
                .toList();

        assertEquals(1, rotas.size());
        assertEquals(Set.of(RequestMethod.GET), rotas.get(0).getMethodsCondition().getMethods());
    }

    @Test
    void escritaERecusadaEListarNaoMudaNada() throws Exception {
        Long encerrado = inserirDiaEncerrado("2026-11-30", "08:15", "2026-11-30T23:48:12-03:00", "5.00");
        lancarNoDia(encerrado, "VENDA", "50.00", null);
        lancarNoDia(encerrado, "SAIDA", "5.00", "SANGRIA");
        DiaDTO emAndamento = criarDiaAtual();
        registrarVenda(emAndamento.getId(), "20.00", "DINHEIRO");
        List<Map<String, Object>> antes = fotografia();
        long dias = contarDias();

        for (String consulta : List.of("", "?dataInicial=2026-11-29", "?dataFinal=2026-11-30", "?dataInicial=x")) {
            int status = restTemplate.getForEntity(url(ENCERRADOS + consulta), Map.class).getStatusCode().value();
            assertTrue(status == 200 || status == 400, consulta + " respondeu " + status);
        }
        HttpClient cliente = HttpClient.newHttpClient();
        for (String endereco : List.of(url(ENCERRADOS), url(ENCERRADOS + "?dataInicial=2026-11-29"))) {
            for (String metodo : List.of("POST", "PUT", "PATCH", "DELETE")) {
                HttpResponse<String> resposta = enviar(cliente, endereco, metodo);
                assertEquals(405, resposta.statusCode(), metodo + " " + endereco);
                assertEquals("GET", resposta.headers().firstValue("Allow").orElse(""), metodo + " " + endereco);
            }
        }

        assertEquals(antes, fotografia());
        assertEquals(dias, contarDias());
        assertEquals("ENCERRADO", estadoDoDia(encerrado));
        assertEquals("EM_ANDAMENTO", estadoDoDia(emAndamento.getId()));
        assertFalse(antes.isEmpty());
    }

    @Test
    void escritaNoResumoResponde405EEnderecoInexistente404() throws Exception {
        DiaDTO emAndamento = criarDiaAtual();
        HttpClient cliente = HttpClient.newHttpClient();

        HttpResponse<String> resumo = enviar(cliente, url("/api/v1/dias/" + emAndamento.getId() + "/resumo"), "DELETE");
        assertEquals(405, resumo.statusCode());
        assertEquals("GET", resumo.headers().firstValue("Allow").orElse(""));

        HttpResponse<String> inexistente = enviar(cliente, url("/api/v1/nao-existe"), "GET");
        assertEquals(404, inexistente.statusCode());
        assertTrue(inexistente.body().contains("Endereço não encontrado."), inexistente.body());
    }
}
