package br.com.beneditofogao.business.dia;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dias")
public class DiaController {

    private final IDiaService service;
    private final IResumoDiaService resumoService;

    public DiaController(IDiaService service, IResumoDiaService resumoService) {
        this.service = service;
        this.resumoService = resumoService;
    }

    @GetMapping("/atual")
    public ResponseEntity<DiaDTO> atual() {
        return ResponseEntity.ok(service.buscarAtual());
    }

    /** Somente leitura: calcula o esperado e a diferença sem gravar nada. */
    @PostMapping("/atual/conferir")
    public ResponseEntity<ConferenciaDTO> conferir(
            @RequestBody(required = false) FechamentoEntradaDTO entrada) {
        return ResponseEntity.ok(service.conferirCaixa(entrada));
    }

    @PostMapping("/atual/encerrar")
    public ResponseEntity<EncerramentoDiaDTO> encerrar(
            @RequestBody(required = false) FechamentoEntradaDTO entrada) {
        return ResponseEntity.ok(service.encerrarDia(entrada));
    }

    @GetMapping("/encerrados")
    public ResponseEntity<DiasEncerradosDTO> encerrados() {
        return ResponseEntity.ok(new DiasEncerradosDTO(service.listarEncerrados()));
    }

    /** Somente leitura: não há rota de escrita neste caminho. */
    @GetMapping("/{diaId}/resumo")
    public ResponseEntity<ResumoDiaDTO> resumo(@PathVariable String diaId) {
        return ResponseEntity.ok(resumoService.obterResumo(diaId));
    }
}
