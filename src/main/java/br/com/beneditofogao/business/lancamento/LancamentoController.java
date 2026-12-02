package br.com.beneditofogao.business.lancamento;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Registro de lançamentos do dia. O controlador não expõe leitura, alteração nem
 * exclusão de lançamentos: a listagem e o estorno são da HU-007, e a correção de
 * uma venda é o estorno, nunca a alteração.
 */
@RestController
@RequestMapping("/api/v1/dias/{diaId}/lancamentos")
public class LancamentoController {

    private final ILancamentoService service;

    public LancamentoController(ILancamentoService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<LancamentoDTO> registrar(
            @PathVariable String diaId,
            @RequestBody(required = false) LancamentoDTO entrada) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.registrarVenda(diaId, entrada));
    }
}
