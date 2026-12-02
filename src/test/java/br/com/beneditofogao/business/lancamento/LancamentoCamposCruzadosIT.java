package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class LancamentoCamposCruzadosIT extends LancamentoIntegrationTestBase {

    @Test
    void recusaOsCamposDaVendaNaSaida() {
        Map<String, Object> comCanal = saidaValida();
        comCanal.put("canal", "IFOOD");
        assertRecusa(comCanal, "canal", MensagensLancamento.CANAL_SO_VENDA);

        Map<String, Object> comForma = saidaValida();
        comForma.put("formaPagamento", "PIX");
        assertRecusa(comForma, "formaPagamento", MensagensLancamento.FORMA_PAGAMENTO_SO_VENDA);

        Map<String, Object> comRecebido = saidaValida();
        comRecebido.put("valorRecebido", "50.00");
        assertRecusa(comRecebido, "valorRecebido", MensagensLancamento.VALOR_RECEBIDO_SO_VENDA);
    }

    @Test
    void recusaOsCamposDaSaidaNaVenda() {
        Map<String, Object> comCategoria = vendaValida();
        comCategoria.put("categoria", "SANGRIA");
        assertRecusa(comCategoria, "categoria", MensagensLancamento.CATEGORIA_SO_SAIDA);

        Map<String, Object> comOrigem = vendaValida();
        comOrigem.put("origemRecurso", "GAVETA");
        assertRecusa(comOrigem, "origemRecurso", MensagensLancamento.ORIGEM_RECURSO_SO_SAIDA);
    }

    @Test
    void recusaTipoAusenteOuDiferenteDeVendaEDeSaida() {
        Map<String, Object> semTipo = saidaValida();
        semTipo.remove("tipo");
        assertRecusa(semTipo, "tipo", MensagensLancamento.TIPO_INVALIDO);

        Map<String, Object> outro = saidaValida();
        outro.put("tipo", "OUTRO");
        assertRecusa(outro, "tipo", MensagensLancamento.TIPO_INVALIDO);
    }

    @Test
    void vendasDaHu003EDaHu004ContinuamAceitas() {
        DiaDTO dia = criarDiaAtual();

        var dinheiro = registrar(dia.getId(), vendaValida());
        var pix = registrar(dia.getId(), venda("VENDA", "20.00", "IFOOD", "PIX", null));

        assertEquals(HttpStatus.CREATED, dinheiro.getStatusCode());
        assertEquals(HttpStatus.CREATED, pix.getStatusCode());
        assertNull(dinheiro.getBody().getCategoria());
        assertNull(dinheiro.getBody().getOrigemRecurso());
        assertEquals("32.50", dinheiro.getBody().getValorRecebido());
        assertEquals(2L, contarLancamentos(dia.getId()));
    }

    private void assertRecusa(Map<String, Object> corpo, String campo, String mensagem) {
        DiaDTO dia = criarDiaAtual();

        var resposta = registrarComErro(dia.getId(), corpo);

        assertEquals(400, resposta.getStatusCode().value(), mensagem);
        assertNotNull(resposta.getBody(), mensagem);
        assertEquals("[" + campo + "] " + mensagem, resposta.getBody().get("message"));
        assertEquals(0L, contarLancamentos(dia.getId()), mensagem);
    }
}
