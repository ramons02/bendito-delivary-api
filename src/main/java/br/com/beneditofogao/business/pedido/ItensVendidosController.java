package br.com.beneditofogao.business.pedido;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Leitura da relação de itens vendidos de um dia, em andamento ou encerrado. Não herda do
 * controlador genérico, para não expor escrita: o único caminho é o GET.
 */
@RestController
@RequestMapping("/api/v1/dias/{diaId}/itens-vendidos")
public class ItensVendidosController {

    private final IItensVendidosService service;

    public ItensVendidosController(IItensVendidosService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ItensVendidosDTO> obter(@PathVariable String diaId) {
        return ResponseEntity.ok(service.obterDoDia(diaId));
    }
}
