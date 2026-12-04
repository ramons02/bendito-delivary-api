package br.com.beneditofogao.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "CORS_ORIGENS=http://localhost:5173")
class CorsConfigIT extends AbstractIntegrationTest {

    private HttpHeaders comOrigem(String origem) {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.ORIGIN, origem);
        headers.set(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET");
        return headers;
    }

    @Test
    void origemAutorizadaRecebeOCabecalhoDeLiberacao() {
        var resp = restTemplate.exchange(url("/api/itens-cardapio"), HttpMethod.OPTIONS,
                new HttpEntity<>(comOrigem("http://localhost:5173")), String.class);
        assertEquals("http://localhost:5173", resp.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void origemNaoAutorizadaNaoRecebeLiberacao() {
        var resp = restTemplate.exchange(url("/api/itens-cardapio"), HttpMethod.OPTIONS,
                new HttpEntity<>(comOrigem("http://outro-site.com")), String.class);
        assertNull(resp.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void respostaDeOutraOrigemExpoeONomeDoArquivoBaixado() {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.ORIGIN, "http://localhost:5173");
        var resp = restTemplate.exchange(url("/api/v1/dias/encerrados/exportacao"), HttpMethod.GET,
                new HttpEntity<>(headers), String.class);
        assertEquals("http://localhost:5173", resp.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        assertEquals("Content-Disposition",
                resp.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS));
    }
}
