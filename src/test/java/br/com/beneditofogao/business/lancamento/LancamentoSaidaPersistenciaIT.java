package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpStatus;

class LancamentoSaidaPersistenciaIT extends LancamentoIntegrationTestBase {

    @Test
    void aSaidaContinuaNoDiaDepoisDeUmaNovaLeituraDaAplicacao() {
        DiaDTO dia = criarDiaAtual();
        var resposta = registrar(dia.getId(), saidaValida());
        assertEquals(HttpStatus.CREATED, resposta.getStatusCode());

        // Um cliente novo, sem estado da requisição anterior, lê o mesmo banco.
        DiaDTO depois = new TestRestTemplate().getForEntity(url(ATUAL), DiaDTO.class).getBody();

        assertNotNull(depois);
        assertEquals(dia.getId(), depois.getId());
        assertEquals(1L, depois.getTotalLancamentos());
        assertEquals("60.00", depois.getTotalDespesas());
        Map<String, Object> linha = ultimoLancamento(dia.getId());
        assertEquals("PAGAMENTO_MOTOBOY", linha.get("categoria"));
        assertEquals("CONTA_PIX", linha.get("origem_recurso"));
        assertEquals("Diária", linha.get("descricao"));
    }
}
