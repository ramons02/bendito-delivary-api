package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class LancamentoSaidaSangriaIT extends LancamentoIntegrationTestBase {

    @Test
    void sangriaSemOrigemVaziaOuSoComEspacosEGravadaComGaveta() {
        DiaDTO dia = criarDiaAtual();

        Map<String, Object> semOrigem = saida("100.00", "SANGRIA", null, null);
        Map<String, Object> vazia = saida("100.00", "SANGRIA", "", null);
        Map<String, Object> espacos = saida("100.00", "SANGRIA", "   ", null);

        for (Map<String, Object> corpo : new Map[] {semOrigem, vazia, espacos}) {
            var resposta = registrar(dia.getId(), corpo);
            assertEquals(HttpStatus.CREATED, resposta.getStatusCode());
            assertEquals("SANGRIA", resposta.getBody().getCategoria());
            assertEquals("GAVETA", resposta.getBody().getOrigemRecurso());
            assertEquals("GAVETA", ultimoLancamento(dia.getId()).get("origem_recurso"));
        }
    }

    @Test
    void sangriaComGavetaEAceita() {
        DiaDTO dia = criarDiaAtual();

        var resposta = registrar(dia.getId(), saida("50.00", "SANGRIA", "GAVETA", null));

        assertEquals(HttpStatus.CREATED, resposta.getStatusCode());
        assertEquals("GAVETA", resposta.getBody().getOrigemRecurso());
    }

    @Test
    void sangriaPorContaPixERecusadaENadaEGravado() {
        DiaDTO dia = criarDiaAtual();

        var resposta = registrarComErro(dia.getId(), saida("50.00", "SANGRIA", "CONTA_PIX", null));

        assertEquals(400, resposta.getStatusCode().value());
        assertNotNull(resposta.getBody());
        assertEquals("[origemRecurso] A sangria sempre sai do dinheiro da gaveta.",
                resposta.getBody().get("message"));
        assertEquals(0L, contarLancamentos(dia.getId()));
    }

    @Test
    void sangriaNaoContaComoDespesaNemEntraNoResultado() {
        DiaDTO dia = criarDiaAtual();
        registrar(dia.getId(), venda("VENDA", "100.00", "IFOOD", "PIX", null));
        registrar(dia.getId(), saida("40.00", "SANGRIA", null, null));

        DiaDTO atual = criarDiaAtual();

        assertEquals("0.00", atual.getTotalDespesas());
        assertEquals("40.00", atual.getTotalSangrias());
        assertEquals("100.00", atual.getResultado());
    }
}
