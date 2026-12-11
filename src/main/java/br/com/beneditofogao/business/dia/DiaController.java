package br.com.beneditofogao.business.dia;

import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dias")
public class DiaController {

    private final IDiaService service;
    private final IResumoDiaService resumoService;
    private final IHistoricoService historicoService;
    private final IDetalheDiaService detalheService;
    private final IExportacaoDiaService exportacaoService;

    /** Tipo das respostas de exportação, sempre com a codificação declarada. */
    static final MediaType TEXT_CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    public DiaController(IDiaService service, IResumoDiaService resumoService,
                         IHistoricoService historicoService, IDetalheDiaService detalheService,
                         IExportacaoDiaService exportacaoService) {
        this.service = service;
        this.resumoService = resumoService;
        this.historicoService = historicoService;
        this.detalheService = detalheService;
        this.exportacaoService = exportacaoService;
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

    /**
     * Histórico de dias encerrados (HU-002 estendida pela HU-009). Somente leitura. As
     * datas chegam como texto e são interpretadas pelo serviço, para que um valor
     * inválido responda 400 com a mensagem fixa, e não erro de conversão.
     */
    @GetMapping("/encerrados")
    public ResponseEntity<HistoricoDTO> encerrados(
            @RequestParam(required = false) String dataInicial,
            @RequestParam(required = false) String dataFinal) {
        return ResponseEntity.ok(historicoService.listar(dataInicial, dataFinal));
    }

    /**
     * CSV da lista de dias encerrados do período (HU-011). Somente leitura: não há
     * rota de escrita neste caminho. O caminho literal tem precedência sobre
     * {@code /{diaId}/exportacao}. As datas chegam como texto, como no histórico.
     */
    @GetMapping("/encerrados/exportacao")
    public ResponseEntity<byte[]> exportarEncerrados(
            @RequestParam(required = false) String dataInicial,
            @RequestParam(required = false) String dataFinal) {
        return csv(exportacaoService.exportarLista(dataInicial, dataFinal));
    }

    /** Somente leitura: não há rota de escrita neste caminho. */
    @GetMapping("/{diaId}/resumo")
    public ResponseEntity<ResumoDiaDTO> resumo(@PathVariable String diaId) {
        return ResponseEntity.ok(resumoService.obterResumo(diaId));
    }

    /**
     * Detalhe de um dia encerrado (HU-010). Somente leitura: não há rota de escrita
     * neste caminho. O identificador chega como texto e é interpretado pelo serviço.
     */
    @GetMapping("/{diaId}/detalhe")
    public ResponseEntity<DetalheDiaDTO> detalhe(@PathVariable String diaId) {
        return ResponseEntity.ok(detalheService.obterDetalhe(diaId));
    }

    /**
     * CSV do detalhe de um dia encerrado (HU-011). Somente leitura: não há rota de
     * escrita neste caminho. O identificador chega como texto e é interpretado pelo
     * serviço.
     */
    @GetMapping("/{diaId}/exportacao")
    public ResponseEntity<byte[]> exportarDetalhe(@PathVariable String diaId) {
        return csv(exportacaoService.exportarDetalhe(diaId));
    }

    /** Resposta de download: o arquivo como anexo, com o nome sugerido. */
    private static ResponseEntity<byte[]> csv(ArquivoCsv arquivo) {
        return ResponseEntity.ok()
                .contentType(TEXT_CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(arquivo.nome()).build().toString())
                .body(arquivo.conteudo());
    }
}
