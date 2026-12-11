package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LancamentoSaidaSemEscritaIT extends LancamentoIntegrationTestBase {

    private static final String CORPO =
            "{\"tipo\":\"SAIDA\",\"valor\":\"1.00\",\"categoria\":\"SANGRIA\",\"origemRecurso\":\"GAVETA\"}";

    @Test
    void putPatchEDeleteSaoRecusadosESemAlterarASaida() throws Exception {
        DiaDTO dia = criarDiaAtual();
        assertEquals(201, registrar(dia.getId(), saidaValida()).getStatusCode().value());
        Map<String, Object> antes = ultimoLancamento(dia.getId());

        String endereco = url("/api/v1/dias/" + dia.getId() + "/lancamentos");
        HttpClient cliente = HttpClient.newHttpClient();
        for (String metodo : new String[] {"PUT", "PATCH", "DELETE"}) {
            int status = enviar(cliente, endereco, metodo).statusCode();
            assertTrue(status >= 400, metodo + " respondeu " + status);
        }

        assertEquals(1L, contarLancamentos(dia.getId()));
        assertEquals(antes, ultimoLancamento(dia.getId()));
    }

    private HttpResponse<String> enviar(HttpClient cliente, String endereco, String metodo)
            throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(endereco))
                .header("Content-Type", "application/json")
                .header("Cookie", cabecalhoCookieSessao())
                .method(metodo, HttpRequest.BodyPublishers.ofString(CORPO))
                .build();
        return cliente.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
