package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LancamentoSaidaRecusasIT extends LancamentoIntegrationTestBase {

    @Test
    void recusaValorAusenteInvalidoOuForaDosLimites() {
        assertRecusa(saida(null, "COMPRA_INSUMOS", "GAVETA", null), "valor",
                MensagensLancamento.VALOR_INVALIDO);
        assertRecusa(saida("abc", "COMPRA_INSUMOS", "GAVETA", null), "valor",
                MensagensLancamento.VALOR_INVALIDO);
        assertRecusa(saida("10.555", "COMPRA_INSUMOS", "GAVETA", null), "valor",
                MensagensLancamento.VALOR_CASAS_DECIMAIS);
        assertRecusa(saida("0.00", "COMPRA_INSUMOS", "GAVETA", null), "valor",
                MensagensLancamento.VALOR_MAIOR_QUE_ZERO);
        assertRecusa(saida("100000.00", "COMPRA_INSUMOS", "GAVETA", null), "valor",
                MensagensLancamento.VALOR_SAIDA_ACIMA_DO_LIMITE);
    }

    @Test
    void recusaCategoriaAusenteOuForaDaLista() {
        assertRecusa(saida("10.00", null, "GAVETA", null), "categoria",
                MensagensLancamento.CATEGORIA_OBRIGATORIA);
        assertRecusa(saida("10.00", "ALUGUEL", "GAVETA", null), "categoria",
                MensagensLancamento.CATEGORIA_INVALIDA);
    }

    @Test
    void recusaOrigemAusenteForaDaListaOuContaPixNaSangria() {
        assertRecusa(saida("10.00", "COMPRA_INSUMOS", null, null), "origemRecurso",
                MensagensLancamento.ORIGEM_RECURSO_OBRIGATORIA);
        assertRecusa(saida("10.00", "COMPRA_INSUMOS", "COFRE", null), "origemRecurso",
                MensagensLancamento.ORIGEM_RECURSO_INVALIDA);
        assertRecusa(saida("10.00", "SANGRIA", "CONTA_PIX", null), "origemRecurso",
                MensagensLancamento.SANGRIA_SO_GAVETA);
    }

    @Test
    void recusaDescricaoLonga() {
        assertRecusa(saida("10.00", "COMPRA_INSUMOS", "GAVETA", "a".repeat(81)), "descricao",
                MensagensLancamento.DESCRICAO_LONGA);
    }

    @Test
    void recusaDiaInexistenteEDiaIdEmFormatoInvalido() {
        var inexistente = registrarComErro(999999L, saidaValida());
        assertEquals(404, inexistente.getStatusCode().value());
        assertEquals("Dia não encontrado.", inexistente.getBody().get("mensagem"));

        var formatoInvalido = registrarComErro("abc", saidaValida());
        assertEquals(404, formatoInvalido.getStatusCode().value());
        assertEquals("Dia não encontrado.", formatoInvalido.getBody().get("mensagem"));
    }

    @Test
    void corpoInvalidoComDiaInexistenteRespondeQuatrocentos() {
        var resposta = registrarComErro(999999L, saida("10.00", null, "GAVETA", null));

        assertEquals(400, resposta.getStatusCode().value());
        assertEquals("[categoria] " + MensagensLancamento.CATEGORIA_OBRIGATORIA,
                resposta.getBody().get("message"));
    }

    private void assertRecusa(Map<String, Object> corpo, String campo, String mensagem) {
        DiaDTO dia = criarDiaAtual();

        var resposta = registrarComErro(dia.getId(), corpo);

        assertEquals(400, resposta.getStatusCode().value(), mensagem);
        Map erro = resposta.getBody();
        assertNotNull(erro, mensagem);
        assertEquals("[" + campo + "] " + mensagem, erro.get("message"));
        assertEquals("WARNING", erro.get("severity"));
        assertEquals(400, erro.get("status"));
        assertEquals(0L, contarLancamentos(dia.getId()), mensagem);
    }
}
