package br.com.beneditofogao.business.conta;

import br.com.beneditofogao.business.sessao.MensagensSessao;
import br.com.beneditofogao.business.sessao.SessaoAtiva;
import br.com.beneditofogao.business.sessao.SessaoFiltro;
import br.com.beneditofogao.core.controllers.response.ApiResponse;
import br.com.beneditofogao.core.exceptions.ErrorResponse;
import br.com.beneditofogao.core.exceptions.Severity;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Minha conta: trocar a própria senha e o próprio usuário (HU-024, História 2). A conta e a
 * sessão em uso vêm da {@link SessaoAtiva} guardada pelo filtro da sessão. A senha atual errada
 * responde {@code 400} no campo, nunca {@code 401}, que a tela trata como sessão perdida.
 */
@RestController
@RequestMapping("/api/v1/minha-conta")
public class MinhaContaController {

    private final IMinhaContaService service;

    public MinhaContaController(IMinhaContaService service) {
        this.service = service;
    }

    @PutMapping("/senha")
    public ResponseEntity<?> trocarSenha(@RequestAttribute(SessaoFiltro.ATRIBUTO_SESSAO) SessaoAtiva sessao,
                                         @RequestBody(required = false) TrocaSenhaRequest pedido) {
        ResultadoMinhaConta resultado = service.trocarSenha(sessao, pedido);
        if (resultado instanceof ResultadoMinhaConta.Feita) {
            return ResponseEntity.noContent().build();
        }
        return recusa(resultado);
    }

    @PutMapping("/usuario")
    public ResponseEntity<?> trocarUsuario(@RequestAttribute(SessaoFiltro.ATRIBUTO_SESSAO) SessaoAtiva sessao,
                                           @RequestBody(required = false) TrocaUsuarioRequest pedido) {
        ResultadoMinhaConta resultado = service.trocarUsuario(sessao, pedido);
        if (resultado instanceof ResultadoMinhaConta.Feita feita) {
            return ResponseEntity.ok(Map.of("usuario", feita.usuario()));
        }
        return recusa(resultado);
    }

    private static ResponseEntity<?> recusa(ResultadoMinhaConta resultado) {
        if (resultado instanceof ResultadoMinhaConta.Bloqueada bloqueada) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .header(HttpHeaders.RETRY_AFTER, String.valueOf(bloqueada.segundos()))
                    .body(ApiResponse.erro(MensagensSessao.LOGIN_BLOQUEADO));
        }
        ResultadoMinhaConta.Recusada recusada = (ResultadoMinhaConta.Recusada) resultado;
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                new ErrorResponse("[" + recusada.campo() + "] " + recusada.mensagem(), Severity.WARNING, 400));
    }

    /** Corpo que não é JSON legível: recusado com mensagem própria, sem virar erro interno. */
    @ExceptionHandler({HttpMessageNotReadableException.class, HttpMediaTypeNotSupportedException.class})
    public ResponseEntity<ErrorResponse> corpoIlegivel(Exception e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(MensagensConta.CORPO_INVALIDO, Severity.WARNING, 400));
    }

    /** O autor foi desativado antes de a ação ser feita: a sessão deixa de valer. */
    @ExceptionHandler(AutorDesativadoException.class)
    public ResponseEntity<ApiResponse<Void>> autorDesativado(AutorDesativadoException e) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.erro(MensagensSessao.NAO_AUTENTICADO));
    }
}
