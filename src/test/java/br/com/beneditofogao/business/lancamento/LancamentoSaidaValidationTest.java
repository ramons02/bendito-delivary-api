package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import org.junit.jupiter.api.Test;

class LancamentoSaidaValidationTest {

    private static final String[] AUSENTES = {null, "", "   "};

    private final LancamentoValidation validation = new LancamentoValidation();

    @Test
    void aceitaSaidaCompletaDeCadaCategoriaECadaOrigem() {
        for (CategoriaSaida categoria : CategoriaSaida.values()) {
            for (OrigemRecurso origem : OrigemRecurso.values()) {
                if (categoria == CategoriaSaida.SANGRIA && origem == OrigemRecurso.CONTA_PIX) {
                    continue;
                }
                LancamentoDTO saida = saida("60.00", categoria.name(), origem.name());
                assertDoesNotThrow(() -> validation.validar(saida), categoria + " " + origem);
            }
        }
    }

    @Test
    void recusaTipoAusenteOuInexistente() {
        for (String tipo : new String[] {null, "", "OUTRO", "saida"}) {
            LancamentoDTO saida = saidaValida();
            saida.setTipo(tipo);
            assertRecusa(saida, "tipo", MensagensLancamento.TIPO_INVALIDO);
        }
    }

    @Test
    void recusaValorPelaMesmaRegraDaVendaComTetoProprio() {
        assertRecusa(comValor(null), "valor", MensagensLancamento.VALOR_INVALIDO);
        assertRecusa(comValor("abc"), "valor", MensagensLancamento.VALOR_INVALIDO);
        assertRecusa(comValor("1e3"), "valor", MensagensLancamento.VALOR_INVALIDO);
        assertRecusa(comValor("+5"), "valor", MensagensLancamento.VALOR_INVALIDO);
        assertRecusa(comValor("   "), "valor", MensagensLancamento.VALOR_INVALIDO);
        assertRecusa(comValor("10.555"), "valor", MensagensLancamento.VALOR_CASAS_DECIMAIS);
        assertRecusa(comValor("0.00"), "valor", MensagensLancamento.VALOR_MAIOR_QUE_ZERO);
        assertRecusa(comValor("-5.00"), "valor", MensagensLancamento.VALOR_MAIOR_QUE_ZERO);
        assertRecusa(comValor("100000.00"), "valor", MensagensLancamento.VALOR_SAIDA_ACIMA_DO_LIMITE);
    }

    @Test
    void aceitaOsValoresDeBordaEComEspacosNasPontas() {
        for (String valor : new String[] {"0.01", "99999.99", "  60.00  "}) {
            assertDoesNotThrow(() -> validation.validar(comValor(valor)), valor);
        }
    }

    @Test
    void recusaOsCamposDaVendaNaSaida() {
        LancamentoDTO comCanal = saidaValida();
        comCanal.setCanal("IFOOD");
        assertRecusa(comCanal, "canal", MensagensLancamento.CANAL_SO_VENDA);

        LancamentoDTO comForma = saidaValida();
        comForma.setFormaPagamento("PIX");
        assertRecusa(comForma, "formaPagamento", MensagensLancamento.FORMA_PAGAMENTO_SO_VENDA);

        LancamentoDTO comRecebido = saidaValida();
        comRecebido.setValorRecebido("50.00");
        assertRecusa(comRecebido, "valorRecebido", MensagensLancamento.VALOR_RECEBIDO_SO_VENDA);
    }

    @Test
    void osCamposDaVendaNulosVaziosOuSoComEspacosValemComoAusentesNaSaida() {
        for (String ausente : AUSENTES) {
            LancamentoDTO saida = saidaValida();
            saida.setCanal(ausente);
            saida.setFormaPagamento(ausente);
            saida.setValorRecebido(ausente);
            assertDoesNotThrow(() -> validation.validar(saida));
        }
    }

    @Test
    void recusaCategoriaAusenteOuForaDaLista() {
        for (String ausente : AUSENTES) {
            assertRecusa(saida("60.00", ausente, "GAVETA"), "categoria",
                    MensagensLancamento.CATEGORIA_OBRIGATORIA);
        }
        assertRecusa(saida("60.00", "ALUGUEL", "GAVETA"), "categoria",
                MensagensLancamento.CATEGORIA_INVALIDA);
    }

    @Test
    void recusaOrigemAusenteForaDaSangriaEOrigemForaDaLista() {
        for (String ausente : AUSENTES) {
            assertRecusa(saida("60.00", "COMPRA_INSUMOS", ausente), "origemRecurso",
                    MensagensLancamento.ORIGEM_RECURSO_OBRIGATORIA);
        }
        assertRecusa(saida("60.00", "COMPRA_INSUMOS", "COFRE"), "origemRecurso",
                MensagensLancamento.ORIGEM_RECURSO_INVALIDA);
        assertRecusa(saida("60.00", "SANGRIA", "COFRE"), "origemRecurso",
                MensagensLancamento.ORIGEM_RECURSO_INVALIDA);
    }

    @Test
    void aceitaSangriaSemOrigemERecusaSangriaPorContaPix() {
        for (String ausente : AUSENTES) {
            LancamentoDTO sangria = saida("100.00", "SANGRIA", ausente);
            assertDoesNotThrow(() -> validation.validar(sangria));
        }
        assertDoesNotThrow(() -> validation.validar(saida("100.00", "SANGRIA", "GAVETA")));
        assertRecusa(saida("100.00", "SANGRIA", "CONTA_PIX"), "origemRecurso",
                MensagensLancamento.SANGRIA_SO_GAVETA);
    }

    @Test
    void recusaCategoriaEOrigemNaVendaEAceitaVaziasComoAusentes() {
        LancamentoDTO comCategoria = vendaValida();
        comCategoria.setCategoria("SANGRIA");
        assertRecusa(comCategoria, "categoria", MensagensLancamento.CATEGORIA_SO_SAIDA);

        LancamentoDTO comOrigem = vendaValida();
        comOrigem.setOrigemRecurso("GAVETA");
        assertRecusa(comOrigem, "origemRecurso", MensagensLancamento.ORIGEM_RECURSO_SO_SAIDA);

        for (String ausente : AUSENTES) {
            LancamentoDTO venda = vendaValida();
            venda.setCategoria(ausente);
            venda.setOrigemRecurso(ausente);
            assertDoesNotThrow(() -> validation.validar(venda));
        }
    }

    @Test
    void descricaoComOitentaCaracteresEAceitaEComOitentaEUmERecusada() {
        LancamentoDTO oitenta = saidaValida();
        oitenta.setDescricao("  " + "a".repeat(80) + "  ");
        assertDoesNotThrow(() -> validation.validar(oitenta));

        LancamentoDTO soEspacos = saidaValida();
        soEspacos.setDescricao("     ");
        assertDoesNotThrow(() -> validation.validar(soEspacos));

        LancamentoDTO oitentaEUm = saidaValida();
        oitentaEUm.setDescricao("a".repeat(81));
        assertRecusa(oitentaEUm, "descricao", MensagensLancamento.DESCRICAO_LONGA);
    }

    @Test
    void segueAOrdemDosCamposDoContrato() {
        LancamentoDTO saida = new LancamentoDTO();
        saida.setTipo("SAIDA");
        saida.setCanal("IFOOD");
        saida.setFormaPagamento("PIX");
        saida.setValorRecebido("1.00");
        saida.setOrigemRecurso("COFRE");
        saida.setDescricao("a".repeat(81));
        assertEquals("valor", recusa(saida).getField());

        saida.setValor("60.00");
        assertEquals("canal", recusa(saida).getField());

        saida.setCanal(null);
        assertEquals("formaPagamento", recusa(saida).getField());

        saida.setFormaPagamento(null);
        assertEquals("valorRecebido", recusa(saida).getField());

        saida.setValorRecebido(null);
        assertEquals("categoria", recusa(saida).getField());

        saida.setCategoria("SANGRIA");
        assertEquals("origemRecurso", recusa(saida).getField());

        saida.setOrigemRecurso("GAVETA");
        assertEquals("descricao", recusa(saida).getField());
    }

    @Test
    void naVendaACategoriaVemDepoisDoValorRecebidoEAntesDaDescricao() {
        LancamentoDTO venda = vendaValida();
        venda.setValorRecebido(null);
        venda.setCategoria("SANGRIA");
        venda.setDescricao("a".repeat(81));
        assertEquals("valorRecebido", recusa(venda).getField());

        venda.setValorRecebido("50.00");
        assertEquals("categoria", recusa(venda).getField());

        venda.setCategoria(null);
        venda.setOrigemRecurso("GAVETA");
        assertEquals("origemRecurso", recusa(venda).getField());

        venda.setOrigemRecurso(null);
        assertEquals("descricao", recusa(venda).getField());
    }

    @Test
    void interpretaASangriaSemOrigemComoGaveta() {
        assertEquals(OrigemRecurso.GAVETA,
                validation.interpretarOrigemRecurso(null, CategoriaSaida.SANGRIA));
        assertEquals(OrigemRecurso.GAVETA,
                validation.interpretarOrigemRecurso("  ", CategoriaSaida.SANGRIA));
        assertEquals(OrigemRecurso.CONTA_PIX,
                validation.interpretarOrigemRecurso("CONTA_PIX", CategoriaSaida.COMPRA_INSUMOS));
    }

    private void assertRecusa(LancamentoDTO entrada, String campo, String mensagem) {
        FieldValidationException erro = recusa(entrada);
        assertEquals(campo, erro.getField(), mensagem);
        assertEquals(mensagem, erro.getMessage());
    }

    private FieldValidationException recusa(LancamentoDTO entrada) {
        return assertThrows(FieldValidationException.class, () -> validation.validar(entrada));
    }

    private LancamentoDTO comValor(String valor) {
        return saida(valor, "PAGAMENTO_MOTOBOY", "CONTA_PIX");
    }

    private LancamentoDTO saidaValida() {
        return saida("60.00", "PAGAMENTO_MOTOBOY", "CONTA_PIX");
    }

    private LancamentoDTO saida(String valor, String categoria, String origemRecurso) {
        LancamentoDTO saida = new LancamentoDTO();
        saida.setTipo("SAIDA");
        saida.setValor(valor);
        saida.setCategoria(categoria);
        saida.setOrigemRecurso(origemRecurso);
        return saida;
    }

    private LancamentoDTO vendaValida() {
        LancamentoDTO venda = new LancamentoDTO();
        venda.setTipo("VENDA");
        venda.setValor("32.50");
        venda.setCanal("WHATSAPP_BALCAO");
        venda.setFormaPagamento("DINHEIRO");
        venda.setValorRecebido("50.00");
        return venda;
    }
}
