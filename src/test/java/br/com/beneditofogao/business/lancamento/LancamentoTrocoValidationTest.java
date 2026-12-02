package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import org.junit.jupiter.api.Test;

class LancamentoTrocoValidationTest {

    private final LancamentoValidation validation = new LancamentoValidation();

    @Test
    void emDinheiroExigeOValorRecebido() {
        for (String ausente : new String[] {null, "", "   "}) {
            assertRecusa(dinheiro("32.50", ausente), MensagensLancamento.VALOR_RECEBIDO_OBRIGATORIO);
        }
    }

    @Test
    void foraDeDinheiroAceitaORecebidoAusenteNuloVazioOuSoComEspacos() {
        for (String ausente : new String[] {null, "", "   "}) {
            LancamentoDTO venda = dinheiro("32.50", ausente);
            venda.setFormaPagamento("PIX");
            assertDoesNotThrow(() -> validation.validar(venda));
        }
    }

    @Test
    void foraDeDinheiroRecusaORecebidoInformado() {
        LancamentoDTO venda = dinheiro("32.50", "50.00");
        venda.setFormaPagamento("CARTAO_CREDITO");

        assertRecusa(venda, MensagensLancamento.VALOR_RECEBIDO_SO_EM_DINHEIRO);
    }

    @Test
    void recusaFormatoInvalido() {
        for (String invalido : new String[] {"abc", "1e3", "+5", "5,00", "."}) {
            assertRecusa(dinheiro("0.01", invalido), MensagensLancamento.VALOR_RECEBIDO_INVALIDO);
        }
    }

    @Test
    void recusaMaisDeDuasCasasDecimais() {
        assertRecusa(dinheiro("32.50", "50.555"), MensagensLancamento.VALOR_RECEBIDO_CASAS_DECIMAIS);
    }

    @Test
    void recusaRecebidoAcimaDoTetoEAceitaOTeto() {
        assertRecusa(dinheiro("32.50", "100000.00"), MensagensLancamento.VALOR_RECEBIDO_ACIMA_DO_LIMITE);
        assertDoesNotThrow(() -> validation.validar(dinheiro("32.50", "99999.99")));
    }

    @Test
    void recusaRecebidoMenorQueAVendaInclusiveZeroENegativo() {
        assertRecusa(dinheiro("32.50", "32.49"), MensagensLancamento.VALOR_RECEBIDO_MENOR_QUE_VENDA);
        assertRecusa(dinheiro("32.50", "0"), MensagensLancamento.VALOR_RECEBIDO_MENOR_QUE_VENDA);
        assertRecusa(dinheiro("32.50", "-5.00"), MensagensLancamento.VALOR_RECEBIDO_MENOR_QUE_VENDA);
    }

    @Test
    void aceitaRecebidoIgualAoValorEComEspacosNasPontas() {
        assertDoesNotThrow(() -> validation.validar(dinheiro("32.50", "32.50")));
        assertDoesNotThrow(() -> validation.validar(dinheiro("32.50", "  50.00  ")));
    }

    @Test
    void oRecebidoVemDepoisDaFormaDePagamentoEAntesDaDescricao() {
        LancamentoDTO venda = dinheiro("32.50", null);
        venda.setFormaPagamento(null);
        venda.setDescricao("a".repeat(81));
        assertEquals("formaPagamento", recusa(venda).getField());

        venda.setFormaPagamento("DINHEIRO");
        assertEquals("valorRecebido", recusa(venda).getField());

        venda.setValorRecebido("50.00");
        assertEquals("descricao", recusa(venda).getField());
    }

    @Test
    void valorInvalidoTemPrioridadeSobreORecebido() {
        assertEquals("valor", recusa(dinheiro("abc", "10.00")).getField());
    }

    private void assertRecusa(LancamentoDTO venda, String mensagem) {
        FieldValidationException erro = recusa(venda);
        assertEquals("valorRecebido", erro.getField());
        assertEquals(mensagem, erro.getMessage());
    }

    private FieldValidationException recusa(LancamentoDTO venda) {
        return assertThrows(FieldValidationException.class, () -> validation.validar(venda));
    }

    private LancamentoDTO dinheiro(String valor, String recebido) {
        LancamentoDTO venda = new LancamentoDTO();
        venda.setTipo("VENDA");
        venda.setValor(valor);
        venda.setCanal("WHATSAPP_BALCAO");
        venda.setFormaPagamento("DINHEIRO");
        venda.setValorRecebido(recebido);
        return venda;
    }
}
