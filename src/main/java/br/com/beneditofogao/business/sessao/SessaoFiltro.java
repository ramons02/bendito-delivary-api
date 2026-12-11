package br.com.beneditofogao.business.sessao;

import br.com.beneditofogao.core.controllers.response.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

/**
 * Exige sessão válida em todo caminho de {@code /api/}, salvo a pré-verificação
 * do navegador ({@code OPTIONS}), as três rotas da sessão e a leitura da identidade da marca
 * ({@code GET} em {@code /api/v1/marca} e {@code /api/v1/marca/logo}, Artigo VI, emenda 1.5.0),
 * as únicas rotas de dados abertas. Qualquer outro método nesses caminhos, e a restauração da
 * marca, exigem sessão. Sem sessão, responde
 * {@code 401} antes do controlador, sem ler nem gravar nada. Toda resposta de
 * {@code /api/} leva {@code Cache-Control: no-store}.
 *
 * <p>Com sessão válida, guarda a {@link SessaoAtiva} no atributo {@link #ATRIBUTO_SESSAO} do
 * pedido, para os controladores saberem a conta e a sessão em uso (HU-024).
 *
 * <p>Fica no módulo da sessão, e não no {@code core/}, porque depende do serviço
 * da sessão; é registrado pela {@code SegurancaConfig}.
 */
public class SessaoFiltro extends OncePerRequestFilter {

    /** Nome do atributo do pedido com a {@link SessaoAtiva}, lido por {@code @RequestAttribute}. */
    public static final String ATRIBUTO_SESSAO = "br.com.beneditofogao.sessaoAtiva";
    static final String PREFIXO_PROTEGIDO = "/api/";
    private static final Set<String> METODOS_ABERTOS_DA_SESSAO = Set.of("POST", "GET", "DELETE");
    /** Leitura da identidade e imagem da logo, abertas só no {@code GET} (HU-024, FR-033). */
    private static final Set<String> LEITURAS_ABERTAS_DA_MARCA = Set.of("/api/v1/marca", "/api/v1/marca/logo");

    private final ISessaoService service;
    private final ObjectMapper json;

    public SessaoFiltro(ISessaoService service, ObjectMapper json) {
        this.service = service;
        this.json = json;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String caminho = caminho(request);
        if (!caminho.startsWith(PREFIXO_PROTEGIDO)) {
            chain.doFilter(request, response);
            return;
        }
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        if (liberado(request.getMethod(), caminho) || sessaoValida(request)) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getOutputStream().write(json.writeValueAsBytes(ApiResponse.erro(MensagensSessao.NAO_AUTENTICADO)));
    }

    private static boolean liberado(String metodo, String caminho) {
        if ("OPTIONS".equals(metodo)) {
            return true;
        }
        if (SessaoController.CAMINHO.equals(caminho) && METODOS_ABERTOS_DA_SESSAO.contains(metodo)) {
            return true;
        }
        return "GET".equals(metodo) && LEITURAS_ABERTAS_DA_MARCA.contains(caminho);
    }

    private boolean sessaoValida(HttpServletRequest request) {
        String codigo = codigoDoCookie(request);
        if (codigo == null) {
            return false;
        }
        Optional<SessaoAtiva> sessao = service.sessaoAtiva(codigo);
        sessao.ifPresent(s -> request.setAttribute(ATRIBUTO_SESSAO, s));
        return sessao.isPresent();
    }

    private static String codigoDoCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (SessaoController.COOKIE.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    /** Caminho já decodificado e normalizado pelo contêiner, o mesmo usado no mapeamento. */
    private static String caminho(HttpServletRequest request) {
        String servletPath = request.getServletPath() == null ? "" : request.getServletPath();
        String pathInfo = request.getPathInfo() == null ? "" : request.getPathInfo();
        return servletPath + pathInfo;
    }
}
