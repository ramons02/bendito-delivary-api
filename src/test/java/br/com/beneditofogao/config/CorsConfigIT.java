package br.com.beneditofogao.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
        var resp = restTemplate.exchange(url("/api/v1/itens-cardapio"), HttpMethod.OPTIONS,
                new HttpEntity<>(comOrigem("http://localhost:5173")), String.class);
        assertEquals("http://localhost:5173", resp.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void origemNaoAutorizadaNaoRecebeLiberacao() {
        var resp = restTemplate.exchange(url("/api/v1/itens-cardapio"), HttpMethod.OPTIONS,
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
        // Desde a HU-013 o Retry-After também é exposto, no mesmo cabeçalho.
        assertTrue(expostos(resp).contains("Content-Disposition"), expostos(resp).toString());
    }

    @Test
    void preVerificacaoSemCookieDeRotaProtegidaELiberadaComCredenciais() {
        HttpHeaders headers = comOrigem("http://localhost:5173");
        headers.set(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST");
        headers.set(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type");
        var resp = restTemplateSemSessao().exchange(url("/api/v1/dias/1/lancamentos"), HttpMethod.OPTIONS,
                new HttpEntity<>(headers), String.class);
        assertEquals(200, resp.getStatusCode().value());
        assertEquals("http://localhost:5173", resp.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        assertEquals("true", resp.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
    }

    @Test
    void preVerificacaoDeOrigemNaoAutorizadaSemCookieNaoRecebeLiberacao() {
        HttpHeaders headers = comOrigem("http://outro-site.com");
        headers.set(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST");
        var resp = restTemplateSemSessao().exchange(url("/api/v1/dias/1/lancamentos"), HttpMethod.OPTIONS,
                new HttpEntity<>(headers), String.class);
        assertNotEquals(401, resp.getStatusCode().value());
        assertNull(resp.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        assertNull(resp.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
    }

    @Test
    void recusaDoLoginExpoeORetryAfterParaATela() {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.ORIGIN, "http://localhost:5173");
        headers.setContentType(MediaType.APPLICATION_JSON);
        var resp = restTemplateSemSessao().exchange(url("/api/v1/sessao"), HttpMethod.POST,
                new HttpEntity<>("{\"usuario\":\"admin\",\"senha\":\"senha-errada\"}", headers), String.class);
        assertEquals(401, resp.getStatusCode().value());
        assertEquals("true", resp.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
        assertTrue(expostos(resp).contains("Retry-After"), expostos(resp).toString());
        assertTrue(expostos(resp).contains("Content-Disposition"), expostos(resp).toString());
    }

    @Test
    void recusaSemSessaoLevaOsCabecalhosDeLiberacaoParaATelaLerO401() {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.ORIGIN, "http://localhost:5173");
        var resp = restTemplateSemSessao().exchange(url("/api/v1/dias/atual"), HttpMethod.GET,
                new HttpEntity<>(headers), String.class);
        assertEquals(401, resp.getStatusCode().value());
        assertEquals("http://localhost:5173", resp.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        assertEquals("true", resp.getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
    }

    private static List<String> expostos(ResponseEntity<String> resp) {
        return resp.getHeaders().getAccessControlExposeHeaders();
    }
}
