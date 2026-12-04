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
 * A rota do resumo é somente leitura: as tentativas de escrita são recusadas sem
 * efeito, e ler o resumo não cria, não encerra e não altera nada.
 */
class ResumoDiaSomenteLeituraIT extends DiaIntegrationTestBase {

    @Autowired
    RequestMappingHandlerMapping mapeamentos;

    private List<Map<String, Object>> fotografia() {
        return jdbc.queryForList("""
                SELECT 'dia' AS tabela, id, estado AS a, encerrado_em::text AS b, ativo::text AS c
                FROM dia
                UNION ALL
                SELECT 'lancamento', id, valor::text, tipo, ativo::text FROM lancamento
                ORDER BY 1, 2
                """);
    }

    private HttpResponse<String> enviar(HttpClient cliente, String endereco, String metodo) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(endereco))
                .header("Content-Type", "application/json")
                .header("Cookie", cabecalhoCookieSessao())
                .method(metodo, HttpRequest.BodyPublishers.ofString("{\"valor\":\"1.00\"}"))
                .build();
        return cliente.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void oCaminhoDoResumoSoExpoeOGet() {
        List<RequestMappingInfo> rotas = mapeamentos.getHandlerMethods().keySet().stream()
                .filter(info -> info.getPatternValues().stream().anyMatch(p -> p.endsWith("/resumo")))
                .toList();

        assertFalse(rotas.isEmpty());
        for (RequestMappingInfo rota : rotas) {
            assertEquals(Set.of(RequestMethod.GET), rota.getMethodsCondition().getMethods(),
                    "rota inesperada: " + rota);
        }
    }

    @Test
    void escritaERecusadaENadaMuda() throws Exception {
        DiaDTO dia = criarDiaAtual();
        registrarVenda(dia.getId(), "20.00", "DINHEIRO");
        registrarSaida(dia.getId(), "5.00", "SANGRIA", "GAVETA");
        List<Map<String, Object>> antes = fotografia();
        long dias = contarDias();

        for (int i = 0; i < 5; i++) {
            assertEquals(200, resumo(dia.getId()).getStatusCode().value());
        }
        String endereco = url("/api/v1/dias/" + dia.getId() + "/resumo");
        HttpClient cliente = HttpClient.newHttpClient();
        for (String metodo : List.of("POST", "PUT", "PATCH", "DELETE")) {
            int status = enviar(cliente, endereco, metodo).statusCode();
            assertTrue(status >= 400, metodo + " respondeu " + status);
        }

        assertEquals(antes, fotografia());
        assertEquals(dias, contarDias());
        assertEquals("EM_ANDAMENTO", estadoDoDia(dia.getId()));
    }

    @Test
    void lerOResumoDeUmDiaInexistenteNaoCriaDia() {
        assertEquals(0L, contarDias());

        assertEquals(404, resumoComErro("1").getStatusCode().value());
        assertEquals(404, resumoComErro("atual").getStatusCode().value());

        assertEquals(0L, contarDias());
    }
}
