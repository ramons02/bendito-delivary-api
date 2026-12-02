package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class LancamentoTrocoControllerIT extends LancamentoIntegrationTestBase {

    @Test
    void vendasForaDeDinheiroSemRecebidoContinuamAceitas() {
        DiaDTO dia = criarDiaAtual();

        for (FormaPagamento forma : FormaPagamento.values()) {
            if (forma == FormaPagamento.DINHEIRO) {
                continue;
            }
            var resposta = registrar(dia.getId(), venda("VENDA", "32.50", "IFOOD", forma.name(), null));

            assertEquals(HttpStatus.CREATED, resposta.getStatusCode(), forma.name());
            assertNotNull(resposta.getBody(), forma.name());
            assertNull(resposta.getBody().getValorRecebido(), forma.name());
            assertNull(resposta.getBody().getTroco(), forma.name());
        }
        assertEquals(5L, contarLancamentos(dia.getId()));
    }

    @Test
    void oTrocoEnviadoNoCorpoEIgnorado() {
        DiaDTO dia = criarDiaAtual();
        Map<String, Object> corpo = vendaValida();
        corpo.put("valorRecebido", "50.00");
        corpo.put("troco", "999.99");

        var resposta = registrar(dia.getId(), corpo);

        assertEquals(HttpStatus.CREATED, resposta.getStatusCode());
        assertNotNull(resposta.getBody());
        assertEquals("17.50", resposta.getBody().getTroco());
        assertFalse(resposta.getBody().isEstornado());
        assertNull(resposta.getBody().getEstornadoEm());
        assertEquals("17.50", jdbc.queryForObject(
                "SELECT troco::text FROM lancamento WHERE dia_id = ?", String.class, dia.getId()));
    }
}
