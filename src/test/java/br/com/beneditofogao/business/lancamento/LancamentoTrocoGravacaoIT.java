package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpStatus;

class LancamentoTrocoGravacaoIT extends LancamentoIntegrationTestBase {

    @Test
    void gravaRecebidoETrocoEmDinheiro() {
        DiaDTO dia = criarDiaAtual();
        Map<String, Object> corpo = vendaValida();
        corpo.put("valorRecebido", "50.00");

        var resposta = registrar(dia.getId(), corpo);

        assertEquals(HttpStatus.CREATED, resposta.getStatusCode());
        assertNotNull(resposta.getBody());
        assertEquals("32.50", resposta.getBody().getValor());
        assertEquals("50.00", resposta.getBody().getValorRecebido());
        assertEquals("17.50", resposta.getBody().getTroco());
        assertFalse(resposta.getBody().isEstornado());
        assertNull(resposta.getBody().getEstornadoEm());

        Map<String, Object> linha = jdbc.queryForMap(
                "SELECT valor_recebido::text AS recebido, troco::text AS troco FROM lancamento WHERE dia_id = ?",
                dia.getId());
        assertEquals("50.00", linha.get("recebido"));
        assertEquals("17.50", linha.get("troco"));
    }

    @Test
    void nasCincoOutrasFormasORecebidoEOTrocoFicamNulos() {
        DiaDTO dia = criarDiaAtual();
        for (FormaPagamento forma : FormaPagamento.values()) {
            if (forma == FormaPagamento.DINHEIRO) {
                continue;
            }
            registrar(dia.getId(), venda("VENDA", "20.00", "TELEFONE", forma.name(), null));
        }

        long comRecebido = jdbc.queryForObject("""
                SELECT COUNT(*) FROM lancamento
                 WHERE dia_id = ? AND (valor_recebido IS NOT NULL OR troco IS NOT NULL)
                """, Long.class, dia.getId());
        assertEquals(0L, comRecebido);
        assertEquals(5L, contarLancamentos(dia.getId()));
    }

    @Test
    void oRecebidoEOTrocoContinuamDepoisDeUmaNovaLeituraDaAplicacao() {
        DiaDTO dia = criarDiaAtual();
        Map<String, Object> corpo = vendaValida();
        corpo.put("valorRecebido", "100.00");
        registrar(dia.getId(), corpo);

        // Um cliente novo, sem estado da requisição anterior, lê o mesmo banco.
        DiaDTO depois = new TestRestTemplate().getForEntity(url(ATUAL), DiaDTO.class).getBody();

        assertNotNull(depois);
        assertEquals(1L, depois.getTotalLancamentos());
        assertEquals("67.50", jdbc.queryForObject(
                "SELECT troco::text FROM lancamento WHERE dia_id = ?", String.class, dia.getId()));
        assertEquals("100.00", jdbc.queryForObject(
                "SELECT valor_recebido::text FROM lancamento WHERE dia_id = ?", String.class, dia.getId()));
    }
}
