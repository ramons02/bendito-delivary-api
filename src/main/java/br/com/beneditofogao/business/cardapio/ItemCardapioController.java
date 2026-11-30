package br.com.beneditofogao.business.cardapio;

import br.com.beneditofogao.core.controllers.GenericController;
import br.com.beneditofogao.core.services.GenericService;
import java.math.BigDecimal;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/itens-cardapio")
public class ItemCardapioController extends GenericController<ItemCardapioDTO> {

    public record ItemCardapioRequest(String nome, BigDecimal preco) {
    }

    private final ItemCardapioService service;

    public ItemCardapioController(ItemCardapioService service) {
        this.service = service;
    }

    @Override
    protected GenericService<?, ItemCardapioDTO, ?> getService() {
        return service;
    }

    @PostMapping
    public ResponseEntity<ItemCardapioDTO> criar(@RequestBody ItemCardapioRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.salvar(paraModel(request)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ItemCardapioDTO> atualizar(@PathVariable Long id, @RequestBody ItemCardapioRequest request) {
        return ResponseEntity.ok(service.atualizar(id, paraModel(request)));
    }

    private ItemCardapioModel paraModel(ItemCardapioRequest request) {
        ItemCardapioModel model = new ItemCardapioModel();
        model.setNome(request.nome());
        model.setPreco(request.preco());
        return model;
    }
}
