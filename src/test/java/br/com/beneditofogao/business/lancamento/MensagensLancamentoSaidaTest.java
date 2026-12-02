package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MensagensLancamentoSaidaTest {

    @Test
    void asOnzeMensagensNovasCoincidemComOContrato() {
        assertEquals("[valor] O valor da saída deve ser de no máximo R$ 99.999,99.",
                "[valor] " + MensagensLancamento.VALOR_SAIDA_ACIMA_DO_LIMITE);
        assertEquals("[canal] O canal de venda só vale para venda.",
                "[canal] " + MensagensLancamento.CANAL_SO_VENDA);
        assertEquals("[formaPagamento] A forma de pagamento só vale para venda.",
                "[formaPagamento] " + MensagensLancamento.FORMA_PAGAMENTO_SO_VENDA);
        assertEquals("[valorRecebido] O valor recebido só vale para venda.",
                "[valorRecebido] " + MensagensLancamento.VALOR_RECEBIDO_SO_VENDA);
        assertEquals("[categoria] Escolha a categoria da saída.",
                "[categoria] " + MensagensLancamento.CATEGORIA_OBRIGATORIA);
        assertEquals("[categoria] Categoria da saída inválida.",
                "[categoria] " + MensagensLancamento.CATEGORIA_INVALIDA);
        assertEquals("[categoria] A categoria só vale para saída.",
                "[categoria] " + MensagensLancamento.CATEGORIA_SO_SAIDA);
        assertEquals("[origemRecurso] Escolha de onde saiu o dinheiro.",
                "[origemRecurso] " + MensagensLancamento.ORIGEM_RECURSO_OBRIGATORIA);
        assertEquals("[origemRecurso] Origem do recurso inválida.",
                "[origemRecurso] " + MensagensLancamento.ORIGEM_RECURSO_INVALIDA);
        assertEquals("[origemRecurso] A sangria sempre sai do dinheiro da gaveta.",
                "[origemRecurso] " + MensagensLancamento.SANGRIA_SO_GAVETA);
        assertEquals("[origemRecurso] A origem do recurso só vale para saída.",
                "[origemRecurso] " + MensagensLancamento.ORIGEM_RECURSO_SO_SAIDA);
    }

    @Test
    void aMensagemDoValorRecebidoNaVendaForaDeDinheiroContinuaADaCalculadora() {
        assertEquals("O valor recebido só vale para pagamento em dinheiro.",
                MensagensLancamento.VALOR_RECEBIDO_SO_EM_DINHEIRO);
    }
}
