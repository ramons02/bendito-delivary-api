package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

class LancamentoSemEscritaIT extends LancamentoIntegrationTestBase {

    private static final String CORPO =
            "{\"tipo\":\"VENDA\",\"valor\":\"99.99\",\"canal\":\"WHATSAPP_BALCAO\","
                    + "\"formaPagamento\":\"DINHEIRO\"}";

    @Autowired
    RequestMappingHandlerMapping mapeamentos;

    @Test
    void oRecursoDeLancamentosSoExpoeORegistroEALeitura() {
        Map<RequestMappingInfo, ?> rotas = mapeamentos.getHandlerMethods().entrySet().stream()
                .filter(entrada -> entrada.getKey().getPatternValues().stream()
                        .anyMatch(padrao -> padrao.endsWith("/lancamentos")))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

        assertFalse(rotas.isEmpty());
        // O registro (POST) e a listagem do dia (GET). Nenhuma rota altera ou exclui.
        Set<RequestMethod> todos = rotas.keySet().stream()
                .flatMap(rota -> rota.getMethodsCondition().getMethods().stream())
                .collect(Collectors.toSet());
        assertEquals(Set.of(RequestMethod.POST, RequestMethod.GET), todos);
        for (Map.Entry<RequestMappingInfo, ?> rota : rotas.entrySet()) {
            Set<RequestMethod> metodos = rota.getKey().getMethodsCondition().getMethods();
            assertEquals(1, metodos.size(), "rota inesperada: " + rota.getKey());
        }
    }

    @Test
    void putPatchEDeleteSaoRecusadosESemAlterarAVenda() throws Exception {
        DiaDTO dia = criarDiaAtual();
        var resposta = registrar(dia.getId(), vendaValida());
        assertEquals(201, resposta.getStatusCode().value());
        assertNotNull(resposta.getBody());

        String endereco = url("/api/v1/dias/" + dia.getId() + "/lancamentos");
        HttpClient cliente = HttpClient.newHttpClient();

        assertTrue(enviar(cliente, endereco, "PUT").statusCode() >= 400);
        assertTrue(enviar(cliente, endereco, "PATCH").statusCode() >= 400);
        assertTrue(enviar(cliente, endereco, "DELETE").statusCode() >= 400);

        assertEquals(1L, contarLancamentos(dia.getId()));
        assertEquals("32.50", valorDoUltimoLancamento(dia.getId()));
        assertEquals("Marmita grande", descricaoDoUltimoLancamento(dia.getId()));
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
