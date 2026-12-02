package br.com.beneditofogao.business.dia;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dias")
public class DiaController {

    private final IDiaService service;

    public DiaController(IDiaService service) {
        this.service = service;
    }

    @GetMapping("/atual")
    public ResponseEntity<DiaDTO> atual() {
        return ResponseEntity.ok(service.buscarAtual());
    }
}
