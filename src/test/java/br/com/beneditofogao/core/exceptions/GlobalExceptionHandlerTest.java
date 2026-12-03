package br.com.beneditofogao.core.exceptions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import br.com.beneditofogao.core.controllers.response.ApiResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class GlobalExceptionHandlerTest {

    private static final String MENSAGEM_FIXA = "Erro interno. Tente novamente em instantes.";

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void excecaoGenericaDevolve500ComMensagemFixaSemDetalheInterno() {
        Exception e = new RuntimeException("falha ao conectar com senha=abc");

        ResponseEntity<ApiResponse<Void>> resposta = handler.handleGeneric(e);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, resposta.getStatusCode());
        ApiResponse<Void> corpo = resposta.getBody();
        assertNotNull(corpo);
        assertFalse(corpo.isSucesso());
        assertEquals(MENSAGEM_FIXA, corpo.getMensagem());
        assertFalse(corpo.getMensagem().contains("senha=abc"));
        assertFalse(String.valueOf(corpo.getErros()).contains("senha=abc"));
    }

    @Test
    void negocioContinuaCom422() {
        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT,
            handler.handleNegocio(new NegocioException("regra")).getStatusCode());
    }

    @Test
    void entidadeNaoEncontradaContinuaCom404() {
        assertEquals(HttpStatus.NOT_FOUND,
            handler.handleNotFound(new EntidadeNaoEncontradaException("Item", 1L)).getStatusCode());
    }

    @Test
    void businessContinuaCom422() {
        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT,
            handler.handleBusiness(new BusinessException("regra")).getStatusCode());
    }

    @Test
    void validacaoDeCampoContinuaCom400() {
        assertEquals(HttpStatus.BAD_REQUEST,
            handler.handleFieldValidation(new FieldValidationException("nome", "obrigatório")).getStatusCode());
    }
}
