package br.com.beneditofogao.business.dia;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dias")
public class DiaController {

    public record EncerrarDiaRequest(String diaId) {
    }

    private final IDiaService service;

    public DiaController(IDiaService service) {
        this.service = service;
    }

    @GetMapping("/atual")
    public ResponseEntity<DiaDTO> atual() {
        return ResponseEntity.ok(service.buscarAtual());
    }

    @PostMapping("/atual/encerrar")
    public ResponseEntity<EncerramentoDiaDTO> encerrar(
            @RequestBody(required = false) EncerrarDiaRequest request) {
        return ResponseEntity.ok(service.encerrarDia(request == null ? null : request.diaId()));
    }

    @GetMapping("/encerrados")
    public ResponseEntity<DiasEncerradosDTO> encerrados() {
        return ResponseEntity.ok(new DiasEncerradosDTO(service.listarEncerrados()));
    }
}
