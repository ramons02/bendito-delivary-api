package br.com.beneditofogao.business.sessao;

import br.com.beneditofogao.core.controllers.response.ApiResponse;
import br.com.beneditofogao.core.exceptions.ErrorResponse;
import br.com.beneditofogao.core.exceptions.Severity;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Entrar, confirmar a sessão e sair: as únicas rotas de {@code /api/} abertas sem
 * sessão. O código da sessão viaja só no cookie {@code bf_sessao}, que a tela não lê.
 */
@RestController
@RequestMapping(SessaoController.CAMINHO)
public class SessaoController {

    public static final String CAMINHO = "/api/v1/sessao";
    public static final String COOKIE = "bf_sessao";
    static final String CAMINHO_DO_COOKIE = "/api";

    private final ISessaoService service;
    private final SessaoPropriedades propriedades;

    public SessaoController(ISessaoService service, SessaoPropriedades propriedades) {
        this.service = service;
        this.propriedades = propriedades;
    }

    @PostMapping
    public ResponseEntity<?> entrar(@RequestBody(required = false) EntradaRequest entrada,
                                    @CookieValue(name = COOKIE, required = false) String codigoAtual) {
        ResultadoEntrada resultado = service.entrar(entrada, codigoAtual);
        if (resultado instanceof ResultadoEntrada.Aberta aberta) {
            return ResponseEntity.ok()
                    .header(HttpHeaders.SET_COOKIE,
                            cookie(aberta.codigo(), aberta.sessao().segundosRestantes()).toString())
                    .body(aberta.sessao());
        }
        if (resultado instanceof ResultadoEntrada.Bloqueada bloqueada) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .header(HttpHeaders.RETRY_AFTER, String.valueOf(bloqueada.segundosRestantesBloqueio()))
                    .body(ApiResponse.erro(MensagensSessao.LOGIN_BLOQUEADO));
        }
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.erro(MensagensSessao.CREDENCIAIS_INVALIDAS));
    }

    @GetMapping
    public ResponseEntity<?> confirmar(@CookieValue(name = COOKIE, required = false) String codigo) {
        return service.confirmar(codigo)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ApiResponse.erro(MensagensSessao.NAO_AUTENTICADO)));
    }

    @DeleteMapping
    public ResponseEntity<Void> sair(@CookieValue(name = COOKIE, required = false) String codigo) {
        service.sair(codigo);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", 0).toString()).build();
    }

    /**
     * Corpo que não é JSON legível: recusado como usuário em branco, sem contar
     * tentativa e sem abrir sessão, em vez de virar erro interno.
     */
    @ExceptionHandler({HttpMessageNotReadableException.class, HttpMediaTypeNotSupportedException.class})
    public ResponseEntity<ErrorResponse> corpoIlegivel(Exception e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse("[" + SessaoValidation.CAMPO_USUARIO + "] "
                        + MensagensSessao.CREDENCIAIS_OBRIGATORIAS, Severity.WARNING, 400));
    }

    private ResponseCookie cookie(String valor, long segundos) {
        return ResponseCookie.from(COOKIE, valor)
                .path(CAMINHO_DO_COOKIE)
                .httpOnly(true)
                .secure(propriedades.cookieSeguro())
                .sameSite("Strict")
                .maxAge(Duration.ofSeconds(segundos))
                .build();
    }
}
