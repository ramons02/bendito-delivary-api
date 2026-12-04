package br.com.beneditofogao.business.sessao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class SessaoFiltroTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Mock ISessaoService service;
    @Mock FilterChain cadeia;

    private SessaoFiltro filtro;

    @BeforeEach
    void preparar() {
        filtro = new SessaoFiltro(service, JSON);
    }

    private static MockHttpServletRequest pedido(String metodo, String caminho) {
        MockHttpServletRequest pedido = new MockHttpServletRequest(metodo, caminho);
        pedido.setServletPath(caminho);
        return pedido;
    }

    @Test
    void preVerificacaoPassaSemConsultarASessao() throws Exception {
        MockHttpServletRequest pedido = pedido("OPTIONS", "/api/v1/dias/atual");
        MockHttpServletResponse resposta = new MockHttpServletResponse();

        filtro.doFilter(pedido, resposta, cadeia);

        verify(cadeia).doFilter(pedido, resposta);
        verifyNoInteractions(service);
        assertEquals("no-store", resposta.getHeader("Cache-Control"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"POST", "GET", "DELETE"})
    void rotasDaSessaoPassamSemSessao(String metodo) throws Exception {
        MockHttpServletRequest pedido = pedido(metodo, "/api/v1/sessao");
        MockHttpServletResponse resposta = new MockHttpServletResponse();

        filtro.doFilter(pedido, resposta, cadeia);

        verify(cadeia).doFilter(pedido, resposta);
        verifyNoInteractions(service);
        assertEquals("no-store", resposta.getHeader("Cache-Control"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"PUT", "PATCH"})
    void outrosMetodosDaRotaDaSessaoExigemSessao(String metodo) throws Exception {
        MockHttpServletRequest pedido = pedido(metodo, "/api/v1/sessao");
        MockHttpServletResponse resposta = new MockHttpServletResponse();

        filtro.doFilter(pedido, resposta, cadeia);

        assertEquals(401, resposta.getStatus());
        verifyNoInteractions(cadeia);
    }

    @Test
    void caminhoParecidoComOdaSessaoExigeSessao() throws Exception {
        MockHttpServletRequest pedido = pedido("GET", "/api/v1/sessao/extra");
        MockHttpServletResponse resposta = new MockHttpServletResponse();

        filtro.doFilter(pedido, resposta, cadeia);

        assertEquals(401, resposta.getStatus());
        verifyNoInteractions(cadeia);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/marca", "/api/v1/marca/logo"})
    void leiturasDaMarcaPassamSemSessao(String caminho) throws Exception {
        MockHttpServletRequest pedido = pedido("GET", caminho);
        MockHttpServletResponse resposta = new MockHttpServletResponse();

        filtro.doFilter(pedido, resposta, cadeia);

        verify(cadeia).doFilter(pedido, resposta);
        verifyNoInteractions(service);
        assertEquals("no-store", resposta.getHeader("Cache-Control"));
    }

    @ParameterizedTest
    @CsvSource({"PUT, /api/v1/marca", "POST, /api/v1/marca/restauracao", "GET, /api/v1/marca/restauracao",
            "DELETE, /api/v1/marca", "DELETE, /api/v1/marca/logo", "POST, /api/v1/marca", "PUT, /api/v1/marca/logo",
            "GET, /api/v1/marca/outra", "GET, /api/v1/marca/logo/extra"})
    void escritaDaMarcaEOutrosCaminhosExigemSessao(String metodo, String caminho) throws Exception {
        MockHttpServletRequest pedido = pedido(metodo, caminho);
        MockHttpServletResponse resposta = new MockHttpServletResponse();

        filtro.doFilter(pedido, resposta, cadeia);

        assert401(resposta);
        verifyNoInteractions(cadeia, service);
    }

    @Test
    void caminhoForaDeApiPassaSemCacheControl() throws Exception {
        MockHttpServletRequest pedido = pedido("GET", "/actuator/health");
        MockHttpServletResponse resposta = new MockHttpServletResponse();

        filtro.doFilter(pedido, resposta, cadeia);

        verify(cadeia).doFilter(pedido, resposta);
        verifyNoInteractions(service);
        assertNull(resposta.getHeader("Cache-Control"));
    }

    @Test
    void semCookieRecebe401EmJsonENaoChamaACadeia() throws Exception {
        MockHttpServletRequest pedido = pedido("POST", "/api/v1/dias/1/lancamentos");
        MockHttpServletResponse resposta = new MockHttpServletResponse();

        filtro.doFilter(pedido, resposta, cadeia);

        assert401(resposta);
        verifyNoInteractions(cadeia, service);
    }

    @Test
    void outroCookieSemOdaSessaoRecebe401() throws Exception {
        MockHttpServletRequest pedido = pedido("GET", "/api/v1/dias/atual");
        pedido.setCookies(new Cookie("outro", "valor"));
        MockHttpServletResponse resposta = new MockHttpServletResponse();

        filtro.doFilter(pedido, resposta, cadeia);

        assert401(resposta);
        verifyNoInteractions(cadeia, service);
    }

    @Test
    void codigoDesconhecidoOuSessaoVencidaRecebe401() throws Exception {
        when(service.sessaoAtiva("vencido")).thenReturn(Optional.empty());
        MockHttpServletRequest pedido = pedido("GET", "/api/itens-cardapio");
        pedido.setCookies(new Cookie("bf_sessao", "vencido"));
        MockHttpServletResponse resposta = new MockHttpServletResponse();

        filtro.doFilter(pedido, resposta, cadeia);

        assert401(resposta);
        verify(cadeia, never()).doFilter(pedido, resposta);
    }

    @Test
    void sessaoValidaChamaACadeia() throws Exception {
        when(service.sessaoAtiva("valido")).thenReturn(Optional.of(new SessaoAtiva(7L, 3L, "admin", 100)));
        MockHttpServletRequest pedido = pedido("GET", "/api/v1/dias/atual");
        pedido.setCookies(new Cookie("outro", "x"), new Cookie("bf_sessao", "valido"));
        MockHttpServletResponse resposta = new MockHttpServletResponse();

        filtro.doFilter(pedido, resposta, cadeia);

        verify(cadeia).doFilter(pedido, resposta);
        assertEquals(200, resposta.getStatus());
        assertEquals("no-store", resposta.getHeader("Cache-Control"));
    }

    @Test
    void sessaoValidaChegaACadeiaNoAtributoDoPedido() throws Exception {
        SessaoAtiva ativa = new SessaoAtiva(7L, 3L, "admin", 100);
        when(service.sessaoAtiva("valido")).thenReturn(Optional.of(ativa));
        MockHttpServletRequest pedido = pedido("PUT", "/api/v1/minha-conta/senha");
        pedido.setCookies(new Cookie("bf_sessao", "valido"));
        MockHttpServletResponse resposta = new MockHttpServletResponse();
        Object[] visto = new Object[1];
        doAnswer(chamada -> {
            visto[0] = ((MockHttpServletRequest) chamada.getArgument(0)).getAttribute(SessaoFiltro.ATRIBUTO_SESSAO);
            return null;
        }).when(cadeia).doFilter(pedido, resposta);

        filtro.doFilter(pedido, resposta, cadeia);

        assertSame(ativa, visto[0]);
        verify(service, never()).confirmar("valido");
    }

    @Test
    void semSessaoValidaNaoGuardaOAtributo() throws Exception {
        when(service.sessaoAtiva("vencido")).thenReturn(Optional.empty());
        MockHttpServletRequest pedido = pedido("GET", "/api/v1/contas");
        pedido.setCookies(new Cookie("bf_sessao", "vencido"));
        MockHttpServletResponse resposta = new MockHttpServletResponse();

        filtro.doFilter(pedido, resposta, cadeia);

        assertNull(pedido.getAttribute(SessaoFiltro.ATRIBUTO_SESSAO));
        assert401(resposta);
    }

    private static void assert401(MockHttpServletResponse resposta) throws Exception {
        assertEquals(401, resposta.getStatus());
        assertTrue(resposta.getContentType().startsWith("application/json"), resposta.getContentType());
        assertEquals("UTF-8", resposta.getCharacterEncoding());
        Map<?, ?> corpo = JSON.readValue(resposta.getContentAsString(StandardCharsets.UTF_8), Map.class);
        assertEquals(false, corpo.get("sucesso"));
        assertEquals("Faça o login para continuar.", corpo.get("mensagem"));
        assertNull(corpo.get("dados"));
        assertEquals(List.of("Faça o login para continuar."), corpo.get("erros"));
        assertEquals("no-store", resposta.getHeader("Cache-Control"));
    }
}
