package br.com.beneditofogao.business.lancamento;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Registro, listagem e estorno dos lançamentos do dia. O controlador não expõe
 * alteração nem exclusão de lançamentos: a correção de um lançamento é o estorno,
 * nunca a alteração.
 */
@RestController
@RequestMapping("/api/v1/dias/{diaId}/lancamentos")
public class LancamentoController {

    private final ILancamentoService service;

    public LancamentoController(ILancamentoService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<MovimentacoesDiaDTO> listar(@PathVariable String diaId) {
        return ResponseEntity.ok(service.listar(diaId));
    }

    @PostMapping
    public ResponseEntity<LancamentoDTO> registrar(
            @PathVariable String diaId,
            @RequestBody(required = false) LancamentoDTO entrada) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.registrar(diaId, entrada));
    }

    /** Sem corpo: um corpo enviado é ignorado. */
    @PostMapping("/{lancamentoId}/estorno")
    public ResponseEntity<LancamentoDTO> estornar(
            @PathVariable String diaId,
            @PathVariable String lancamentoId) {
        return ResponseEntity.ok(service.estornar(diaId, lancamentoId));
    }
}
