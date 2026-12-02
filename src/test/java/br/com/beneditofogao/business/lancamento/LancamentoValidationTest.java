package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class LancamentoValidationTest {

    private final LancamentoValidation validation = new LancamentoValidation();

    @Test
    void aceitaVendaCompleta() {
        assertDoesNotThrow(() -> validation.validar(vendaValida()));
    }

    @Test
    void recusaTipoAusente() {
        LancamentoDTO venda = vendaValida();
        venda.setTipo(null);

        FieldValidationException erro = recusa(venda);

        assertEquals("tipo", erro.getField());
        assertEquals(MensagensLancamento.TIPO_INVALIDO, erro.getMessage());
    }

    @Test
    void recusaTipoDiferenteDeVenda() {
        LancamentoDTO venda = vendaValida();
        venda.setTipo("SAIDA");

        FieldValidationException erro = recusa(venda);

        assertEquals("tipo", erro.getField());
        assertEquals(MensagensLancamento.TIPO_INVALIDO, erro.getMessage());
    }

    @Test
    void recusaValorAusente() {
        LancamentoDTO venda = vendaValida();
        venda.setValor(null);

        FieldValidationException erro = recusa(venda);

        assertEquals("valor", erro.getField());
        assertEquals(MensagensLancamento.VALOR_INVALIDO, erro.getMessage());
    }

    @Test
    void recusaValorComFormatoInvalido() {
        for (String valor : new String[] {"abc", "1e3", "+5", "10,50", "-.5"}) {
            LancamentoDTO venda = vendaValida();
            venda.setValor(valor);

            FieldValidationException erro = recusa(venda);

            assertEquals("valor", erro.getField(), valor);
            assertEquals(MensagensLancamento.VALOR_INVALIDO, erro.getMessage(), valor);
        }
    }

    @Test
    void recusaValorComMaisDeDuasCasasDecimais() {
        LancamentoDTO venda = vendaValida();
        venda.setValor("10.555");

        FieldValidationException erro = recusa(venda);

        assertEquals("valor", erro.getField());
        assertEquals(MensagensLancamento.VALOR_CASAS_DECIMAIS, erro.getMessage());
    }

    @Test
    void recusaValorZeroOuNegativo() {
        for (String valor : new String[] {"0", "0.00", "-5.00"}) {
            LancamentoDTO venda = vendaValida();
            venda.setValor(valor);

            FieldValidationException erro = recusa(venda);

            assertEquals("valor", erro.getField(), valor);
            assertEquals(MensagensLancamento.VALOR_MAIOR_QUE_ZERO, erro.getMessage(), valor);
        }
    }

    @Test
    void recusaValorAcimaDoLimite() {
        LancamentoDTO venda = vendaValida();
        venda.setValor("100000.00");

        FieldValidationException erro = recusa(venda);

        assertEquals("valor", erro.getField());
        assertEquals(MensagensLancamento.VALOR_ACIMA_DO_LIMITE, erro.getMessage());
    }

    @Test
    void segueAOrdemDoValorAntesDeCompararComZeroEObjeto() {
        LancamentoDTO venda = vendaValida();
        venda.setValor("-5.000");

        FieldValidationException erro = recusa(venda);

        assertEquals(MensagensLancamento.VALOR_CASAS_DECIMAIS, erro.getMessage());
    }

    @Test
    void aceitaOsValoresDeBorda() {
        for (String valor : new String[] {"0.01", "99999.99", "10.", " 32.50 "}) {
            LancamentoDTO venda = vendaValida();
            venda.setValor(valor);
            assertDoesNotThrow(() -> validation.validar(venda), valor);
        }
    }

    @Test
    void interpretaOValorAparadoComDuasCasas() {
        assertEquals(new BigDecimal("32.50"), validation.interpretarValor(" 32.50 "));
    }

    @Test
    void recusaCanalAusente() {
        LancamentoDTO venda = vendaValida();
        venda.setCanal(null);

        FieldValidationException erro = recusa(venda);

        assertEquals("canal", erro.getField());
        assertEquals(MensagensLancamento.CANAL_OBRIGATORIO, erro.getMessage());
    }

    @Test
    void recusaCanalForaDaLista() {
        LancamentoDTO venda = vendaValida();
        venda.setCanal("PIX");

        FieldValidationException erro = recusa(venda);

        assertEquals("canal", erro.getField());
        assertEquals(MensagensLancamento.CANAL_INVALIDO, erro.getMessage());
    }

    @Test
    void recusaFormaDePagamentoAusente() {
        LancamentoDTO venda = vendaValida();
        venda.setFormaPagamento(null);

        FieldValidationException erro = recusa(venda);

        assertEquals("formaPagamento", erro.getField());
        assertEquals(MensagensLancamento.FORMA_PAGAMENTO_OBRIGATORIA, erro.getMessage());
    }

    @Test
    void recusaFormaDePagamentoForaDaLista() {
        LancamentoDTO venda = vendaValida();
        venda.setFormaPagamento("BOLETO");

        FieldValidationException erro = recusa(venda);

        assertEquals("formaPagamento", erro.getField());
        assertEquals(MensagensLancamento.FORMA_PAGAMENTO_INVALIDA, erro.getMessage());
    }

    @Test
    void aceitaDescricaoComOitentaCaracteresERecusaComOitentaEUm() {
        LancamentoDTO venda = vendaValida();
        venda.setDescricao("a".repeat(80));
        assertDoesNotThrow(() -> validation.validar(venda));

        venda.setDescricao("a".repeat(81));
        FieldValidationException erro = recusa(venda);

        assertEquals("descricao", erro.getField());
        assertEquals(MensagensLancamento.DESCRICAO_LONGA, erro.getMessage());
    }

    @Test
    void descricaoSoComEspacosValeComoAusente() {
        assertNull(validation.normalizarDescricao("   "));
        assertNull(validation.normalizarDescricao(null));
        assertEquals("Marmita grande", validation.normalizarDescricao("  Marmita grande  "));
    }

    @Test
    void segueAOrdemDosCampos() {
        LancamentoDTO venda = new LancamentoDTO();
        assertEquals("tipo", recusa(venda).getField());

        venda.setTipo("VENDA");
        assertEquals("valor", recusa(venda).getField());

        venda.setValor("32.50");
        assertEquals("canal", recusa(venda).getField());

        venda.setCanal("WHATSAPP_BALCAO");
        assertEquals("formaPagamento", recusa(venda).getField());

        venda.setFormaPagamento("DINHEIRO");
        venda.setDescricao("a".repeat(81));
        assertEquals("valorRecebido", recusa(venda).getField());

        venda.setValorRecebido("50.00");
        assertEquals("descricao", recusa(venda).getField());
    }

    private FieldValidationException recusa(LancamentoDTO venda) {
        return assertThrows(FieldValidationException.class, () -> validation.validar(venda));
    }

    private LancamentoDTO vendaValida() {
        LancamentoDTO venda = new LancamentoDTO();
        venda.setTipo("VENDA");
        venda.setValor("32.50");
        venda.setCanal("WHATSAPP_BALCAO");
        venda.setFormaPagamento("DINHEIRO");
        // Recebido no teto, para valer com qualquer valor de venda aceito.
        venda.setValorRecebido("99999.99");
        return venda;
    }
}
