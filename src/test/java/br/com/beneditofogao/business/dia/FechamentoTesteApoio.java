package br.com.beneditofogao.business.dia;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Encerra um dia pela API real como a tela faz desde a HU-008: confere o caixa com
 * um valor contado válido e confirma com o esperado devolvido. Usado pelos testes
 * que só precisam de um dia encerrado, para que não dependam do corpo do encerramento.
 */
public final class FechamentoTesteApoio {

    public static final String CONFERIR = "/api/v1/dias/atual/conferir";
    public static final String ENCERRAR = "/api/v1/dias/atual/encerrar";
    public static final String CONTADO_PADRAO = "0";
    /** Esperado usado quando a conferência é recusada, para a recusa do encerramento ser a mesma. */
    public static final String ESPERADO_SEM_CONFERENCIA = "0.00";

    private FechamentoTesteApoio() {
    }

    /** Corpo do encerramento para os testes unitários do serviço, sem banco: esperado zero. */
    public static FechamentoEntradaDTO entrada(String diaId) {
        return new FechamentoEntradaDTO(diaId, CONTADO_PADRAO, null, ESPERADO_SEM_CONFERENCIA);
    }

    /**
     * Corpo completo do encerramento: confere o caixa e usa o esperado devolvido. Se a
     * conferência for recusada (dia inexistente, já encerrado ou sem movimentações), usa
     * um esperado válido qualquer, e o encerramento responde a mesma recusa de dia.
     */
    public static Map<String, String> corpoEncerramento(TestRestTemplate rest, Function<String, String> url,
                                                         String diaId) {
        Map<String, String> corpo = new HashMap<>();
        corpo.put("diaId", diaId);
        corpo.put("valorContado", CONTADO_PADRAO);
        String esperado = ESPERADO_SEM_CONFERENCIA;
        if (diaId != null) {
            ResponseEntity<Map> conferencia = rest.postForEntity(url.apply(CONFERIR), json(corpo), Map.class);
            if (conferencia.getStatusCode().is2xxSuccessful()) {
                esperado = (String) conferencia.getBody().get("valorEsperado");
            }
        }
        corpo.put("valorEsperado", esperado);
        return corpo;
    }

    public static <T> ResponseEntity<T> encerrar(TestRestTemplate rest, Function<String, String> url,
                                                 String diaId, Class<T> tipo) {
        return rest.postForEntity(url.apply(ENCERRAR), json(corpoEncerramento(rest, url, diaId)), tipo);
    }

    public static HttpEntity<Map<String, String>> json(Map<String, String> corpo) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(corpo, cabecalhos);
    }

    /** Totais zerados do resumo, para simular o repositório nos testes unitários. */
    public static ResumoDiaTotais totaisZerados() {
        return new ResumoDiaTotais(BigDecimal.ZERO, Map.of(), BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
