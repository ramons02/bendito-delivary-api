package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LancamentoTrocoRecusasIT extends LancamentoIntegrationTestBase {

    @Test
    void recusaDinheiroSemRecebido() {
        Map<String, Object> corpo = vendaValida();
        corpo.remove("valorRecebido");
        assertRecusa(corpo, MensagensLancamento.VALOR_RECEBIDO_OBRIGATORIO);
    }

    @Test
    void recusaRecebidoForaDeDinheiro() {
        Map<String, Object> corpo = venda("VENDA", "32.50", "IFOOD", "PIX", null);
        corpo.put("valorRecebido", "50.00");
        assertRecusa(corpo, MensagensLancamento.VALOR_RECEBIDO_SO_EM_DINHEIRO);
    }

    @Test
    void recusaRecebidoComFormatoInvalidoCasasTetoOuMenorQueAVenda() {
        assertRecusa(comRecebido("abc"), MensagensLancamento.VALOR_RECEBIDO_INVALIDO);
        assertRecusa(comRecebido("50.555"), MensagensLancamento.VALOR_RECEBIDO_CASAS_DECIMAIS);
        assertRecusa(comRecebido("100000.00"), MensagensLancamento.VALOR_RECEBIDO_ACIMA_DO_LIMITE);
        assertRecusa(comRecebido("32.49"), MensagensLancamento.VALOR_RECEBIDO_MENOR_QUE_VENDA);
    }

    @Test
    void corpoInvalidoComDiaInexistenteResponde400() {
        Map<String, Object> corpo = comRecebido("10.00");

        var resposta = registrarComErro(999999L, corpo);

        assertEquals(400, resposta.getStatusCode().value());
        assertNotNull(resposta.getBody());
        assertEquals("[valorRecebido] " + MensagensLancamento.VALOR_RECEBIDO_MENOR_QUE_VENDA,
                resposta.getBody().get("message"));
    }

    private Map<String, Object> comRecebido(String recebido) {
        Map<String, Object> corpo = vendaValida();
        corpo.put("valorRecebido", recebido);
        return corpo;
    }

    private void assertRecusa(Map<String, Object> corpo, String mensagem) {
        DiaDTO dia = criarDiaAtual();

        var resposta = registrarComErro(dia.getId(), corpo);

        assertEquals(400, resposta.getStatusCode().value(), mensagem);
        Map erro = resposta.getBody();
        assertNotNull(erro, mensagem);
        assertEquals("[valorRecebido] " + mensagem, erro.get("message"));
        assertEquals("WARNING", erro.get("severity"));
        assertEquals(0L, contarLancamentos(dia.getId()), mensagem);
    }
}
