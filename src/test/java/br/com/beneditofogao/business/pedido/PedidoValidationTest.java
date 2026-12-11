package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.com.beneditofogao.business.lancamento.CanalVenda;
import br.com.beneditofogao.business.lancamento.FormaPagamento;
import br.com.beneditofogao.business.lancamento.MensagensLancamento;
import br.com.beneditofogao.business.pedido.IPedidoValidation.ItemConferido;
import br.com.beneditofogao.business.pedido.IPedidoValidation.PedidoConferido;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class PedidoValidationTest {

    private final PedidoValidation validation = new PedidoValidation();

    static PedidoEntradaDTO valido() {
        PedidoEntradaDTO entrada = new PedidoEntradaDTO();
        entrada.setCliente("Maria");
        entrada.setTelefone("91988887777");
        entrada.setObservacao("sem pimenta");
        entrada.setCanal("WHATSAPP_BALCAO");
        entrada.setFormaPagamento("DINHEIRO");
        entrada.setValorRecebido("100.00");
        entrada.setTotal("64.00");
        entrada.setItens(new ArrayList<>(List.of(
                new ItemPedidoEntradaDTO("3", "2"), new ItemPedidoEntradaDTO("7", "1"))));
        return entrada;
    }

    private void recusa(PedidoEntradaDTO entrada, String campo, String mensagem) {
        FieldValidationException e = assertThrows(FieldValidationException.class, () -> validation.validar(entrada));
        assertEquals(campo, e.getField());
        assertEquals(mensagem, e.getMessage());
    }

    private static String repetir(char c, int vezes) {
        return String.valueOf(c).repeat(vezes);
    }

    @Test
    void aceitaOPedidoDoContratoENormaliza() {
        PedidoEntradaDTO entrada = valido();
        entrada.setCliente("  Maria  ");
        entrada.setObservacao("  sem pimenta  ");
        entrada.setTotal(" 64.00 ");
        entrada.setValorRecebido(" 100 ");

        PedidoConferido pedido = validation.validar(entrada);

        assertEquals("Maria", pedido.cliente());
        assertEquals("91988887777", pedido.telefone());
        assertEquals("sem pimenta", pedido.observacao());
        assertEquals(CanalVenda.WHATSAPP_BALCAO, pedido.canal());
        assertEquals(FormaPagamento.DINHEIRO, pedido.formaPagamento());
        assertEquals(0, new BigDecimal("64").compareTo(pedido.total()));
        assertEquals(0, new BigDecimal("100").compareTo(pedido.valorRecebido()));
        assertEquals(List.of(new ItemConferido(3L, 2), new ItemConferido(7L, 1)), pedido.itens());
    }

    // cliente

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void clienteAusenteOuSoComEspacos(String cliente) {
        PedidoEntradaDTO entrada = valido();
        entrada.setCliente(cliente);
        recusa(entrada, "cliente", MensagensPedido.CLIENTE_OBRIGATORIO);
    }

    @Test
    void clienteCom60CaracteresEAceitoE61Recusado() {
        PedidoEntradaDTO entrada = valido();
        entrada.setCliente(repetir('a', 60));
        assertEquals(60, validation.validar(entrada).cliente().length());

        entrada.setCliente(repetir('a', 61));
        recusa(entrada, "cliente", MensagensPedido.CLIENTE_LONGO);
    }

    // telefone

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void telefoneVazioValeComoAusente(String telefone) {
        PedidoEntradaDTO entrada = valido();
        entrada.setTelefone(telefone);
        assertNull(validation.validar(entrada).telefone());
    }

    @ParameterizedTest
    @ValueSource(strings = {"9198888777", "91988887777", " 91988887777 "})
    void telefoneCom10Ou11DigitosEAceito(String telefone) {
        PedidoEntradaDTO entrada = valido();
        entrada.setTelefone(telefone);
        assertEquals(telefone.trim(), validation.validar(entrada).telefone());
    }

    @ParameterizedTest
    @ValueSource(strings = {"919888877", "919888877771", "(91) 98888-7777", "91a98888b7777",
        "٩١٩٨٨٨٨٧٧٧٧", "9198888777７"})
    void telefoneForaDoFormatoERecusado(String telefone) {
        PedidoEntradaDTO entrada = valido();
        entrada.setTelefone(telefone);
        recusa(entrada, "telefone", MensagensPedido.TELEFONE_INVALIDO);
    }

    // itens

    @Test
    void itensAusentesOuVazios() {
        PedidoEntradaDTO entrada = valido();
        entrada.setItens(null);
        recusa(entrada, "itens", MensagensPedido.ITENS_OBRIGATORIOS);
        entrada.setItens(List.of());
        recusa(entrada, "itens", MensagensPedido.ITENS_OBRIGATORIOS);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"abc", "-1", "+3", "true", "99999999999999999999", "", " 3", "3.0", "١"})
    void identificadorInvalido(String id) {
        PedidoEntradaDTO entrada = valido();
        entrada.setItens(List.of(new ItemPedidoEntradaDTO(id, "1")));
        recusa(entrada, "itens", MensagensPedido.ITEM_INVALIDO);
    }

    @Test
    void elementoNuloEItemInvalido() {
        PedidoEntradaDTO entrada = valido();
        entrada.setItens(Arrays.asList(new ItemPedidoEntradaDTO("3", "1"), null));
        recusa(entrada, "itens", MensagensPedido.ITEM_INVALIDO);
    }

    @Test
    void identificadorComZerosAEsquerdaEAceito() {
        PedidoEntradaDTO entrada = valido();
        entrada.setItens(List.of(new ItemPedidoEntradaDTO("007", "1")));
        assertEquals(7L, validation.validar(entrada).itens().get(0).itemCardapioId());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"0", "1000", "2.5", "x", "-1", "+1", "", "99999999999"})
    void quantidadeInvalida(String quantidade) {
        PedidoEntradaDTO entrada = valido();
        entrada.setItens(List.of(new ItemPedidoEntradaDTO("3", quantidade)));
        recusa(entrada, "itens", MensagensPedido.QUANTIDADE_INVALIDA);
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "999", "007"})
    void quantidadeDe1A999EAceita(String quantidade) {
        PedidoEntradaDTO entrada = valido();
        entrada.setItens(List.of(new ItemPedidoEntradaDTO("3", quantidade)));
        assertEquals(Integer.parseInt(quantidade), validation.validar(entrada).itens().get(0).quantidade());
    }

    @Test
    void itemRepetidoPeloIdentificadorInterpretado() {
        PedidoEntradaDTO entrada = valido();
        entrada.setItens(List.of(new ItemPedidoEntradaDTO("3", "1"), new ItemPedidoEntradaDTO("003", "2")));
        recusa(entrada, "itens", MensagensPedido.ITEM_REPETIDO);
    }

    @Test
    void dentroDeItensCadaElementoEConferidoAntesDaRepeticao() {
        PedidoEntradaDTO entrada = valido();
        // Repetição nos dois primeiros e quantidade inválida no terceiro: vale a quantidade.
        entrada.setItens(List.of(new ItemPedidoEntradaDTO("3", "1"), new ItemPedidoEntradaDTO("3", "1"),
                new ItemPedidoEntradaDTO("4", "0")));
        recusa(entrada, "itens", MensagensPedido.QUANTIDADE_INVALIDA);

        // No mesmo elemento, o identificador vem antes da quantidade.
        entrada.setItens(List.of(new ItemPedidoEntradaDTO("abc", "0")));
        recusa(entrada, "itens", MensagensPedido.ITEM_INVALIDO);

        // Elementos na ordem da lista.
        entrada.setItens(List.of(new ItemPedidoEntradaDTO("3", "0"), new ItemPedidoEntradaDTO("abc", "1")));
        recusa(entrada, "itens", MensagensPedido.QUANTIDADE_INVALIDA);
    }

    // total

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"0", "0.00", "-5.00", "10.555", "1e3", "+5", "abc", "", "  "})
    void totalInvalido(String total) {
        PedidoEntradaDTO entrada = valido();
        entrada.setFormaPagamento("PIX");
        entrada.setValorRecebido(null);
        entrada.setTotal(total);
        recusa(entrada, "total", MensagensPedido.TOTAL_INVALIDO);
    }

    @Test
    void totalAcimaDoTeto() {
        PedidoEntradaDTO entrada = valido();
        entrada.setFormaPagamento("PIX");
        entrada.setValorRecebido(null);
        entrada.setTotal("100000.00");
        recusa(entrada, "total", MensagensPedido.TOTAL_ACIMA_DO_LIMITE);
    }

    @Test
    void totalNoTetoEComEspacosEAceito() {
        PedidoEntradaDTO entrada = valido();
        entrada.setFormaPagamento("PIX");
        entrada.setValorRecebido(null);
        entrada.setTotal("99999.99");
        assertEquals(new BigDecimal("99999.99"), validation.validar(entrada).total());
        entrada.setTotal("  64.00  ");
        assertEquals(new BigDecimal("64.00"), validation.validar(entrada).total());
    }

    // canal e forma

    @Test
    void canalAusenteOuForaDaLista() {
        PedidoEntradaDTO entrada = valido();
        entrada.setCanal(null);
        recusa(entrada, "canal", MensagensLancamento.CANAL_OBRIGATORIO);
        entrada.setCanal(" ");
        recusa(entrada, "canal", MensagensLancamento.CANAL_OBRIGATORIO);
        entrada.setCanal("BALCAO");
        recusa(entrada, "canal", MensagensLancamento.CANAL_INVALIDO);
    }

    @Test
    void formaAusenteOuForaDaLista() {
        PedidoEntradaDTO entrada = valido();
        entrada.setFormaPagamento(null);
        recusa(entrada, "formaPagamento", MensagensLancamento.FORMA_PAGAMENTO_OBRIGATORIA);
        entrada.setFormaPagamento("CHEQUE");
        recusa(entrada, "formaPagamento", MensagensLancamento.FORMA_PAGAMENTO_INVALIDA);
    }

    // valor recebido

    @Test
    void valorRecebidoNaOrdemDaVendaEmDinheiro() {
        PedidoEntradaDTO entrada = valido();
        entrada.setValorRecebido(null);
        recusa(entrada, "valorRecebido", MensagensLancamento.VALOR_RECEBIDO_OBRIGATORIO);
        entrada.setValorRecebido("  ");
        recusa(entrada, "valorRecebido", MensagensLancamento.VALOR_RECEBIDO_OBRIGATORIO);
        entrada.setValorRecebido("abc");
        recusa(entrada, "valorRecebido", MensagensLancamento.VALOR_RECEBIDO_INVALIDO);
        entrada.setValorRecebido("100.555");
        recusa(entrada, "valorRecebido", MensagensLancamento.VALOR_RECEBIDO_CASAS_DECIMAIS);
        entrada.setValorRecebido("100000.00");
        recusa(entrada, "valorRecebido", MensagensLancamento.VALOR_RECEBIDO_ACIMA_DO_LIMITE);
        entrada.setValorRecebido("63.99");
        recusa(entrada, "valorRecebido", MensagensPedido.VALOR_RECEBIDO_MENOR_QUE_TOTAL);
        entrada.setValorRecebido("0");
        recusa(entrada, "valorRecebido", MensagensPedido.VALOR_RECEBIDO_MENOR_QUE_TOTAL);
        entrada.setValorRecebido("-5");
        recusa(entrada, "valorRecebido", MensagensPedido.VALOR_RECEBIDO_MENOR_QUE_TOTAL);
    }

    @Test
    void valorRecebidoIgualAoTotalEAceito() {
        PedidoEntradaDTO entrada = valido();
        entrada.setValorRecebido("64");
        assertEquals(0, new BigDecimal("64.00").compareTo(validation.validar(entrada).valorRecebido()));
    }

    @Test
    void valorRecebidoForaDeDinheiroERecusadoEVazioIgnorado() {
        PedidoEntradaDTO entrada = valido();
        entrada.setFormaPagamento("PIX");
        recusa(entrada, "valorRecebido", MensagensLancamento.VALOR_RECEBIDO_SO_EM_DINHEIRO);
        entrada.setValorRecebido("  ");
        assertNull(validation.validar(entrada).valorRecebido());
    }

    // observação

    @Test
    void observacaoCom100CaracteresEAceitaE101Recusada() {
        PedidoEntradaDTO entrada = valido();
        entrada.setObservacao(repetir('o', 100));
        assertEquals(100, validation.validar(entrada).observacao().length());
        entrada.setObservacao(repetir('o', 101));
        recusa(entrada, "observacao", MensagensPedido.OBSERVACAO_LONGA);
    }

    @Test
    void observacaoSoComEspacosValeComoAusente() {
        PedidoEntradaDTO entrada = valido();
        entrada.setObservacao("   ");
        assertNull(validation.validar(entrada).observacao());
    }

    // ordem entre os campos

    @Test
    void corpoComDoisProblemasRecebeSoOPrimeiroNaOrdemDoContrato() {
        PedidoEntradaDTO entrada = valido();
        entrada.setObservacao(repetir('o', 101));
        entrada.setValorRecebido("1");
        recusa(entrada, "valorRecebido", MensagensPedido.VALOR_RECEBIDO_MENOR_QUE_TOTAL);
        entrada.setFormaPagamento("CHEQUE");
        recusa(entrada, "formaPagamento", MensagensLancamento.FORMA_PAGAMENTO_INVALIDA);
        entrada.setCanal(null);
        recusa(entrada, "canal", MensagensLancamento.CANAL_OBRIGATORIO);
        entrada.setTotal("0");
        recusa(entrada, "total", MensagensPedido.TOTAL_INVALIDO);
        entrada.setItens(List.of());
        recusa(entrada, "itens", MensagensPedido.ITENS_OBRIGATORIOS);
        entrada.setTelefone("123");
        recusa(entrada, "telefone", MensagensPedido.TELEFONE_INVALIDO);
        entrada.setCliente(" ");
        recusa(entrada, "cliente", MensagensPedido.CLIENTE_OBRIGATORIO);
    }

    @Test
    void corpoVazioRecusaOCliente() {
        recusa(new PedidoEntradaDTO(), "cliente", MensagensPedido.CLIENTE_OBRIGATORIO);
    }
}
