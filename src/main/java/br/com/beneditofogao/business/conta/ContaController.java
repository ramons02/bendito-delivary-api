package br.com.beneditofogao.business.conta;

import br.com.beneditofogao.business.sessao.MensagensSessao;
import br.com.beneditofogao.business.sessao.SessaoAtiva;
import br.com.beneditofogao.business.sessao.SessaoFiltro;
import br.com.beneditofogao.core.controllers.response.ApiResponse;
import br.com.beneditofogao.core.exceptions.ErrorResponse;
import br.com.beneditofogao.core.exceptions.Severity;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Seção Contas (HU-024, História 3). O id vem como texto e só vale com dígitos ASCII dentro do
 * alcance de {@code Long}; fora disso, {@code 404} como a conta inexistente. Na redefinição da
 * senha o formato do id é conferido antes do corpo, como pede a ordem do contrato, por isso o
 * corpo é lido aqui.
 */
@RestController
@RequestMapping("/api/v1/contas")
public class ContaController {

    private final IContaService service;
    private final ObjectMapper json;

    public ContaController(IContaService service, ObjectMapper json) {
        this.service = service;
        this.json = json;
    }

    @GetMapping
    public List<ContaDTO> listar(@RequestAttribute(SessaoFiltro.ATRIBUTO_SESSAO) SessaoAtiva sessao) {
        return service.listar(sessao);
    }

    @PostMapping
    public ResponseEntity<ContaDTO> criar(@RequestAttribute(SessaoFiltro.ATRIBUTO_SESSAO) SessaoAtiva sessao,
                                          @RequestBody(required = false) NovaContaRequest pedido) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.criar(sessao, pedido));
    }

    @PutMapping("/{id}/senha")
    public ResponseEntity<Void> redefinirSenha(@RequestAttribute(SessaoFiltro.ATRIBUTO_SESSAO) SessaoAtiva sessao,
                                               @PathVariable String id,
                                               @RequestBody(required = false) String corpo) {
        Long conta = ContaNaoEncontradaException.idDaRota(id);
        service.redefinirSenha(sessao, conta, ler(corpo));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/desativacao")
    public ContaDTO desativar(@RequestAttribute(SessaoFiltro.ATRIBUTO_SESSAO) SessaoAtiva sessao,
                              @PathVariable String id) {
        return service.desativar(sessao, ContaNaoEncontradaException.idDaRota(id));
    }

    @PostMapping("/{id}/reativacao")
    public ContaDTO reativar(@RequestAttribute(SessaoFiltro.ATRIBUTO_SESSAO) SessaoAtiva sessao,
                             @PathVariable String id) {
        return service.reativar(sessao, ContaNaoEncontradaException.idDaRota(id));
    }

    /** Corpo vazio vale como todos os campos vazios; texto que não é JSON legível é recusado. */
    private RedefinicaoSenhaRequest ler(String corpo) {
        if (corpo == null || corpo.isBlank()) {
            return null;
        }
        try {
            return json.readValue(corpo, RedefinicaoSenhaRequest.class);
        } catch (JacksonException e) {
            throw new CorpoIlegivelException();
        }
    }

    /** Corpo da redefinição que não é JSON legível, lido pelo próprio controlador. */
    static class CorpoIlegivelException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    /** Corpo que não é JSON legível: recusado com mensagem própria, sem virar erro interno. */
    @ExceptionHandler({HttpMessageNotReadableException.class, HttpMediaTypeNotSupportedException.class,
            CorpoIlegivelException.class})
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
