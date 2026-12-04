package br.com.beneditofogao.business.pedido;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Registro, lista, leitura e cancelamento dos pedidos do dia. Não há alteração nem
 * exclusão de pedido por estas rotas: o cancelamento é o estorno da venda ligada.
 */
@RestController
@RequestMapping("/api/v1/dias/{diaId}/pedidos")
public class PedidoController {

    private final IPedidoService service;

    public PedidoController(IPedidoService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<PedidoDTO> registrar(
            @PathVariable String diaId,
            @RequestBody(required = false) PedidoEntradaDTO entrada) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.registrar(diaId, entrada));
    }

    @GetMapping
    public ResponseEntity<PedidosDiaDTO> listar(@PathVariable String diaId) {
        return ResponseEntity.ok(service.listar(diaId));
    }

    @GetMapping("/{pedidoId}")
    public ResponseEntity<PedidoDTO> buscar(@PathVariable String diaId, @PathVariable String pedidoId) {
        return ResponseEntity.ok(service.buscar(diaId, pedidoId));
    }

    /** Sem corpo: um corpo enviado é ignorado. */
    @PostMapping("/{pedidoId}/cancelamento")
    public ResponseEntity<PedidoDTO> cancelar(@PathVariable String diaId, @PathVariable String pedidoId) {
        return ResponseEntity.ok(service.cancelar(diaId, pedidoId));
    }
}
