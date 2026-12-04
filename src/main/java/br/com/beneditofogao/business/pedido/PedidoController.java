package br.com.beneditofogao.business.pedido;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Registro do pedido do dia. O controlador só expõe o registro: não há leitura,
 * alteração nem exclusão de pedido por esta rota.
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
}
