package br.com.beneditofogao.business.cardapio;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Cardápio de itens. Não herda do GenericController: o identificador e o parâmetro
 * {@code inativos} chegam como texto, e a troca de situação que inverte o estado não é
 * exposta. Não há rota de exclusão.
 */
@RestController
@RequestMapping("/api/v1/itens-cardapio")
public class ItemCardapioController {

    private final IItemCardapioService service;

    public ItemCardapioController(IItemCardapioService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<ItemCardapioDTO>> listar(@RequestParam(required = false) String inativos) {
        return ResponseEntity.ok(service.listar(inativos));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ItemCardapioDTO> buscar(@PathVariable String id) {
        return ResponseEntity.ok(service.buscar(id));
    }

    @PostMapping
    public ResponseEntity<ItemCardapioDTO> criar(@RequestBody(required = false) ItemCardapioEntrada entrada) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.criar(entrada));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ItemCardapioDTO> atualizar(
            @PathVariable String id, @RequestBody(required = false) ItemCardapioEntrada entrada) {
        return ResponseEntity.ok(service.atualizar(id, entrada));
    }

    /** Sem corpo: um corpo enviado é ignorado. */
    @PatchMapping("/{id}/inativar")
    public ResponseEntity<ItemCardapioDTO> inativar(@PathVariable String id) {
        return ResponseEntity.ok(service.inativar(id));
    }

    /** Sem corpo: um corpo enviado é ignorado. */
    @PatchMapping("/{id}/reativar")
    public ResponseEntity<ItemCardapioDTO> reativar(@PathVariable String id) {
        return ResponseEntity.ok(service.reativar(id));
    }
}
