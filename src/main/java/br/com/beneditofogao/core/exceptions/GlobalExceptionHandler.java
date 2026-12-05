package br.com.beneditofogao.core.exceptions;

import br.com.beneditofogao.core.controllers.response.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Recusa do corpo que não é JSON legível, ou que chega com um tipo de conteúdo diferente
     * de JSON, nas rotas sem tratador próprio.
     */
    public static final String CORPO_ILEGIVEL = "Não foi possível ler os dados enviados.";

    @ExceptionHandler(NegocioException.class)
    public ResponseEntity<ApiResponse<Void>> handleNegocio(NegocioException e) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
            .body(ApiResponse.erro(e.getMessage()));
    }

    @ExceptionHandler(EntidadeNaoEncontradaException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotFound(EntidadeNaoEncontradaException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.erro(e.getMessage()));
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusiness(BusinessException e) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
            .body(ApiResponse.erro(e.getMessage()));
    }

    @ExceptionHandler(FieldValidationException.class)
    public ResponseEntity<ErrorResponse> handleFieldValidation(FieldValidationException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(new ErrorResponse("[" + e.getField() + "] " + e.getMessage(), Severity.WARNING, 400));
    }

    @ExceptionHandler(RuleValidationException.class)
    public ResponseEntity<ErrorResponse> handleRuleValidation(RuleValidationException e) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
            .body(new ErrorResponse(e.getMessage(), Severity.WARNING, 422));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMetodoNaoPermitido(HttpRequestMethodNotSupportedException e) {
        ResponseEntity.BodyBuilder resposta = ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED);
        if (e.getSupportedHttpMethods() != null) {
            resposta.allow(e.getSupportedHttpMethods().toArray(new HttpMethod[0]));
        }
        return resposta.body(ApiResponse.erro("Método não permitido neste endereço."));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleEnderecoInexistente(NoResourceFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.erro("Endereço não encontrado."));
    }

    /**
     * Corpo que não é JSON legível, ou com campo de tipo errado, nas rotas que não têm
     * tratador próprio (a entrada, as contas e a marca têm). Responde {@code 400} em vez
     * de cair no erro interno. O log fica em uma linha, sem a pilha e sem o conteúdo do
     * corpo, que a mensagem da exceção pode repetir.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleCorpoIlegivel(HttpMessageNotReadableException e,
                                                                 HttpServletRequest request) {
        log.warn("Corpo ilegível recusado em {} {}", request.getMethod(), request.getRequestURI());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiResponse.erro(CORPO_ILEGIVEL));
    }

    /**
     * Corpo enviado com tipo de conteúdo que a rota não lê, como {@code text/plain}, nas rotas
     * sem tratador próprio. Responde {@code 400} com a mesma mensagem do corpo ilegível, como
     * já fazem a entrada, Minha conta, as contas e a marca, em vez de cair no erro interno. O
     * log fica em uma linha, sem a pilha e sem o conteúdo do corpo.
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleTipoNaoSuportado(HttpMediaTypeNotSupportedException e,
                                                                    HttpServletRequest request) {
        log.warn("Tipo de conteúdo não suportado recusado em {} {}", request.getMethod(),
            request.getRequestURI());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiResponse.erro(CORPO_ILEGIVEL));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneric(Exception e) {
        log.error("Erro interno não tratado", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiResponse.erro("Erro interno. Tente novamente em instantes."));
    }
}
