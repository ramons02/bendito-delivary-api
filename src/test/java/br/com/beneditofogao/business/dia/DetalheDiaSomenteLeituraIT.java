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
 * O detalhe é somente leitura (HU-010): {@code POST}, {@code PUT}, {@code PATCH} e
 * {@code DELETE} sobre {@code /api/v1/dias/{diaId}/detalhe} são recusados sem efeito,
 * e ler o detalhe várias vezes não cria, não encerra e não altera nada. Ainda não
 * existe tabela de pedido (HU-015); quando existir, ela entra na fotografia.
 */
class DetalheDiaSomenteLeituraIT extends DiaIntegrationTestBase {

    private static final String CAMINHO = "/api/v1/dias/{diaId}/detalhe";

    @Autowired
    RequestMappingHandlerMapping mapeamentos;

    private List<Map<String, Object>> fotografia() {
        return jdbc.queryForList("""
                SELECT 'dia' AS tabela, id, estado AS a, encerrado_em::text AS b, ativo::text AS c,
                       concat_ws('|', troco_inicial, valor_esperado, valor_contado, diferenca) AS d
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
                .method(metodo, HttpRequest.BodyPublishers.ofString("{\"valorContado\":\"0\"}"))
                .build();
        return cliente.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void oCaminhoDoDetalheSoExpoeOGet() {
        List<RequestMappingInfo> rotas = mapeamentos.getHandlerMethods().keySet().stream()
                .filter(info -> info.getPatternValues().contains(CAMINHO))
                .toList();

        assertEquals(1, rotas.size());
        assertEquals(Set.of(RequestMethod.GET), rotas.get(0).getMethodsCondition().getMethods());
    }

    @Test
    void escritaERecusadaELerNaoMudaNada() throws Exception {
        Long encerrado = inserirDiaEncerrado("2026-11-30", "08:15", "2026-11-30T23:48:12-03:00", "5.00");
        lancarNoDia(encerrado, "VENDA", "50.00", null);
        lancarNoDia(encerrado, "SAIDA", "5.00", "SANGRIA");
        Long semConferencia = inserirDiaEncerrado("2026-11-29", "08:00", "2026-11-29T22:00:00-03:00", null);
        Long emAndamento = criarDiaAtual().getId();
        registrarVenda(emAndamento, "20.00", "DINHEIRO");
        List<Map<String, Object>> antes = fotografia();
        long dias = contarDias();

        List<String> identificadores = List.of(encerrado.toString(), semConferencia.toString(),
                emAndamento.toString(), "abc", "atual", String.valueOf(emAndamento + 1000));
        for (int leitura = 0; leitura < 3; leitura++) {
            for (String diaId : identificadores) {
                int status = detalheComoMapa(diaId).getStatusCode().value();
                assertTrue(status == 200 || status == 404 || status == 422, diaId + " respondeu " + status);
            }
        }

        HttpClient cliente = HttpClient.newHttpClient();
        for (String diaId : identificadores) {
            String endereco = url("/api/v1/dias/" + diaId + "/detalhe");
            for (String metodo : List.of("POST", "PUT", "PATCH", "DELETE")) {
                HttpResponse<String> resposta = enviar(cliente, endereco, metodo);
                assertFalse(resposta.statusCode() >= 200 && resposta.statusCode() < 300, metodo + " " + endereco);
                assertEquals(405, resposta.statusCode(), metodo + " " + endereco);
                assertEquals("GET", resposta.headers().firstValue("Allow").orElse(""), metodo + " " + endereco);
            }
        }

        assertEquals(antes, fotografia());
        assertEquals(dias, contarDias());
        assertEquals("ENCERRADO", estadoDoDia(encerrado));
        assertEquals("ENCERRADO", estadoDoDia(semConferencia));
        assertEquals("EM_ANDAMENTO", estadoDoDia(emAndamento));
        assertEquals(200, detalheComoMapa(encerrado).getStatusCode().value());
    }
}
