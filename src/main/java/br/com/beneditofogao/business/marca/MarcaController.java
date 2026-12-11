package br.com.beneditofogao.business.marca;

import br.com.beneditofogao.business.sessao.SessaoAtiva;
import br.com.beneditofogao.business.sessao.SessaoFiltro;
import br.com.beneditofogao.core.controllers.response.ApiResponse;
import br.com.beneditofogao.core.exceptions.ErrorResponse;
import br.com.beneditofogao.core.exceptions.Severity;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Identidade da marca (contrato da marca). {@code GET} da identidade e da logo são abertos pelo
 * filtro da sessão; {@code PUT} e a restauração exigem sessão. O parâmetro {@code v} da logo é
 * ignorado: serve só para a tela trocar de endereço a cada logo nova.
 */
@RestController
@RequestMapping("/api/v1/marca")
public class MarcaController {

    /** Cache da logo: o endereço muda a cada logo nova, então a imagem de um endereço nunca muda. */
    static final String CACHE_DA_LOGO = "public, max-age=31536000, immutable";

    private final IMarcaService service;

    public MarcaController(IMarcaService service) {
        this.service = service;
    }

    @GetMapping
    public MarcaDTO ler() {
        return service.ler();
    }

    /**
     * A imagem com o tipo gravado. O cabeçalho de cache é escrito direto na resposta do servlet,
     * substituindo o {@code no-store} posto pelo filtro; pelo {@code ResponseEntity} ele seria
     * acrescentado como um segundo valor.
     */
    @GetMapping("/logo")
    public ResponseEntity<?> logo(HttpServletResponse resposta) {
        Optional<LogoMarca> logo = service.lerLogo();
        if (logo.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.erro(MensagensMarca.LOGO_PADRAO));
        }
        resposta.setHeader(HttpHeaders.CACHE_CONTROL, CACHE_DA_LOGO);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(logo.get().tipo())).body(logo.get().conteudo());
    }

    @PutMapping
    public MarcaDTO salvar(@RequestAttribute(SessaoFiltro.ATRIBUTO_SESSAO) SessaoAtiva sessao,
                           @RequestBody(required = false) MarcaRequest pedido) {
        return service.salvar(sessao, pedido);
    }

    /** Sem corpo: um corpo enviado é ignorado. */
    @PostMapping("/restauracao")
    public MarcaDTO restaurar(@RequestAttribute(SessaoFiltro.ATRIBUTO_SESSAO) SessaoAtiva sessao) {
        return service.restaurar(sessao);
    }

    /** Corpo que não é JSON legível: recusado com mensagem própria, sem prefixo de campo. */
    @ExceptionHandler({HttpMessageNotReadableException.class, HttpMediaTypeNotSupportedException.class})
    public ResponseEntity<ErrorResponse> corpoIlegivel(Exception e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(MensagensMarca.CORPO_INVALIDO_MARCA, Severity.WARNING, 400));
    }
}
