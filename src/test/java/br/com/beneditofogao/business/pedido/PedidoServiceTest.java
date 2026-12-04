package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.business.cardapio.IItemCardapioRepository;
import br.com.beneditofogao.business.cardapio.ItemCardapioModel;
import br.com.beneditofogao.business.dia.DiaLancamentoGuard;
import br.com.beneditofogao.business.dia.DiaMensagens;
import br.com.beneditofogao.business.dia.DiaModel;
import br.com.beneditofogao.business.dia.DiaNaoEncontradoException;
import br.com.beneditofogao.business.dia.IDiaRepository;
import br.com.beneditofogao.business.lancamento.ILancamentoRepository;
import br.com.beneditofogao.business.lancamento.ILancamentoService;
import br.com.beneditofogao.business.lancamento.LancamentoDTO;
import br.com.beneditofogao.business.lancamento.OrigemLancamento;
import br.com.beneditofogao.core.exceptions.BusinessException;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

class PedidoServiceTest {

    private static final String REGISTRADO_EM = "2026-12-01T12:35:09-03:00";

    private PedidoValidation validation;
    private IPedidoRepository repository;
    private IItemCardapioRepository cardapio;
    private ILancamentoService lancamentos;
    private DiaLancamentoGuard guard;
    private PedidoService service;

    @BeforeEach
    void preparar() {
        validation = spy(new PedidoValidation());
        repository = mock(IPedidoRepository.class);
        cardapio = mock(IItemCardapioRepository.class);
        lancamentos = mock(ILancamentoService.class);
        guard = mock(DiaLancamentoGuard.class);
        service = new PedidoService(validation, repository, cardapio, lancamentos, guard, new PedidoMapper(),
                mock(IDiaRepository.class), mock(ILancamentoRepository.class));

        DiaModel dia = new DiaModel();
        dia.setId(17L);
        when(guard.validar("17")).thenReturn(dia);
        when(cardapio.listarPorIdsParaPedido(any())).thenReturn(List.of(
                item(3L, "Marmita grande", "28.00", true), item(7L, "Suco natural", "8.00", true)));
        when(repository.proximoNumero(17L)).thenReturn(4);
        when(lancamentos.registrarVenda(anyString(), any(), eq(OrigemLancamento.PEDIDO))).thenAnswer(inv -> {
            LancamentoDTO entrada = inv.getArgument(1);
            LancamentoDTO venda = new LancamentoDTO();
            venda.setId(4821L);
            venda.setValor(entrada.getValor().contains(".") ? entrada.getValor() : entrada.getValor() + ".00");
            venda.setCanal(entrada.getCanal());
            venda.setFormaPagamento(entrada.getFormaPagamento());
            venda.setValorRecebido(entrada.getValorRecebido() == null ? null : "100.00");
            venda.setTroco(entrada.getValorRecebido() == null ? null : "36.00");
            venda.setOrigem("PEDIDO");
            venda.setRegistradoEm(REGISTRADO_EM);
            return venda;
        });
        when(repository.inserir(any())).thenAnswer(inv -> {
            PedidoModel pedido = inv.getArgument(0);
            pedido.setId(312L);
            return pedido;
        });
    }

    private static ItemCardapioModel item(Long id, String nome, String preco, boolean ativo) {
        ItemCardapioModel item = new ItemCardapioModel();
        item.setId(id);
        item.setNome(nome);
        item.setPreco(new BigDecimal(preco));
        item.setAtivo(ativo);
        return item;
    }

    private static PedidoEntradaDTO pedido() {
        PedidoEntradaDTO entrada = PedidoValidationTest.valido();
        entrada.setCliente("  Maria  ");
        return entrada;
    }

    @Test
    void segueAOrdemDoContrato() {
        PedidoEntradaDTO entrada = pedido();

        service.registrar("17", entrada);

        InOrder ordem = inOrder(validation, guard, cardapio, repository, lancamentos);
        ordem.verify(validation).validar(entrada);
        ordem.verify(guard).validar("17");
        ordem.verify(cardapio).listarPorIdsParaPedido(List.of(3L, 7L));
        ordem.verify(repository).proximoNumero(17L);
        ordem.verify(lancamentos).registrarVenda(eq("17"), any(), eq(OrigemLancamento.PEDIDO));
        ordem.verify(repository).inserir(any());
        ordem.verify(repository).inserirItens(eq(312L), anyList());
    }

    @Test
    void lancaAVendaComOTotalRecalculadoEADescricaoDoPedido() {
        service.registrar("17", pedido());

        ArgumentCaptor<LancamentoDTO> captor = ArgumentCaptor.forClass(LancamentoDTO.class);
        verify(lancamentos).registrarVenda(eq("17"), captor.capture(), eq(OrigemLancamento.PEDIDO));
        LancamentoDTO venda = captor.getValue();
        assertEquals("VENDA", venda.getTipo());
        assertEquals("64.00", venda.getValor());
        assertEquals("WHATSAPP_BALCAO", venda.getCanal());
        assertEquals("DINHEIRO", venda.getFormaPagamento());
        assertEquals("100.00", venda.getValorRecebido());
        assertEquals("Pedido 4, Maria", venda.getDescricao());
        assertNull(venda.getCategoria());
        assertNull(venda.getOrigemRecurso());
    }

    @Test
    void foraDeDinheiroAVendaVaiSemValorRecebido() {
        PedidoEntradaDTO entrada = pedido();
        entrada.setFormaPagamento("PIX");
        entrada.setValorRecebido(null);

        PedidoDTO resposta = service.registrar("17", entrada);

        ArgumentCaptor<LancamentoDTO> captor = ArgumentCaptor.forClass(LancamentoDTO.class);
        verify(lancamentos).registrarVenda(eq("17"), captor.capture(), eq(OrigemLancamento.PEDIDO));
        assertNull(captor.getValue().getValorRecebido());
        assertNull(resposta.getValorRecebido());
        assertNull(resposta.getTroco());
    }

    @Test
    void gravaOPedidoComAVendaEOsItensComNomeEPrecoDoCardapioNaOrdemDoCorpo() {
        PedidoEntradaDTO entrada = pedido();
        // Ordem do corpo diferente da ordem dos identificadores.
        entrada.setItens(List.of(new ItemPedidoEntradaDTO("7", "1"), new ItemPedidoEntradaDTO("3", "2")));

        PedidoDTO resposta = service.registrar("17", entrada);

        ArgumentCaptor<PedidoModel> pedidoCaptor = ArgumentCaptor.forClass(PedidoModel.class);
        verify(repository).inserir(pedidoCaptor.capture());
        PedidoModel gravado = pedidoCaptor.getValue();
        assertEquals(17L, gravado.getDiaId());
        assertEquals(4, gravado.getNumero());
        assertEquals(4821L, gravado.getLancamentoId());
        assertEquals("Maria", gravado.getCliente());
        assertEquals("91988887777", gravado.getTelefone());
        assertEquals("sem pimenta", gravado.getObservacao());
        assertEquals(OffsetDateTime.parse(REGISTRADO_EM), gravado.getRegistradoEm());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ItemPedidoModel>> itensCaptor = ArgumentCaptor.forClass(List.class);
        verify(repository).inserirItens(eq(312L), itensCaptor.capture());
        List<ItemPedidoModel> itens = itensCaptor.getValue();
        assertEquals(2, itens.size());
        assertEquals(7L, itens.get(0).getItemCardapioId());
        assertEquals("Suco natural", itens.get(0).getNome());
        assertEquals(new BigDecimal("8.00"), itens.get(0).getPrecoUnitario());
        assertEquals(1, itens.get(0).getQuantidade());
        assertEquals(3L, itens.get(1).getItemCardapioId());
        assertEquals("Marmita grande", itens.get(1).getNome());
        assertEquals(new BigDecimal("28.00"), itens.get(1).getPrecoUnitario());
        assertEquals(2, itens.get(1).getQuantidade());

        assertEquals(312L, resposta.getId());
        assertEquals(17L, resposta.getDiaId());
        assertEquals(4, resposta.getNumero());
        assertEquals(REGISTRADO_EM, resposta.getRegistradoEm());
        assertEquals("Maria", resposta.getCliente());
        assertEquals("64.00", resposta.getTotal());
        assertEquals("100.00", resposta.getValorRecebido());
        assertEquals("36.00", resposta.getTroco());
        assertEquals(4821L, resposta.getLancamentoId());
        assertFalse(resposta.isCancelado());
        assertNull(resposta.getCanceladoEm());
        assertEquals("Suco natural", resposta.getItens().get(0).getNome());
        assertEquals("8.00", resposta.getItens().get(0).getSubtotal());
        assertEquals("28.00", resposta.getItens().get(1).getPrecoUnitario());
        assertEquals("56.00", resposta.getItens().get(1).getSubtotal());
    }

    @Test
    void totalEnviadoSemCasasEIgualAoRecalculado() {
        PedidoEntradaDTO entrada = pedido();
        entrada.setTotal("64");
        entrada.setValorRecebido("100");

        assertEquals("64.00", service.registrar("17", entrada).getTotal());
    }

    @Test
    void campoInvalidoNaoConsultaDiaNemGrava() {
        PedidoEntradaDTO entrada = pedido();
        entrada.setCliente(" ");

        assertThrows(FieldValidationException.class, () -> service.registrar("999", entrada));

        verifyNoInteractions(guard, cardapio, repository, lancamentos);
    }

    @Test
    void corpoAusenteRecusaOCliente() {
        FieldValidationException e = assertThrows(FieldValidationException.class,
                () -> service.registrar("17", null));

        assertEquals("cliente", e.getField());
        verifyNoInteractions(guard, cardapio, repository, lancamentos);
    }

    @Test
    void diaComFormatoInvalidoNaoChegaAGuarda() {
        assertThrows(DiaNaoEncontradoException.class, () -> service.registrar("+17", pedido()));
        assertThrows(DiaNaoEncontradoException.class, () -> service.registrar("abc", pedido()));

        verifyNoInteractions(guard, cardapio, repository, lancamentos);
    }

    @Test
    void diaComZerosAEsquerdaChegaAGuardaInterpretado() {
        service.registrar("0017", pedido());

        verify(guard).validar("17");
    }

    @Test
    void guardaRecusaSemLerOCardapioNemGravar() {
        when(guard.validar("18")).thenThrow(new BusinessException(DiaMensagens.DIA_ENCERRADO));

        BusinessException e = assertThrows(BusinessException.class, () -> service.registrar("18", pedido()));

        assertEquals(DiaMensagens.DIA_ENCERRADO, e.getMessage());
        verifyNoInteractions(cardapio, repository, lancamentos);
    }

    @Test
    void itemInativoRecusaSemGravar() {
        when(cardapio.listarPorIdsParaPedido(any())).thenReturn(List.of(
                item(3L, "Marmita grande", "28.00", true), item(7L, "Suco natural", "8.00", false)));

        FieldValidationException e = assertThrows(FieldValidationException.class,
                () -> service.registrar("17", pedido()));

        assertEquals("itens", e.getField());
        assertEquals(MensagensPedido.ITEM_INDISPONIVEL, e.getMessage());
        verifyNoInteractions(repository, lancamentos);
    }

    @Test
    void itemInexistenteRecusaSemGravar() {
        when(cardapio.listarPorIdsParaPedido(any())).thenReturn(List.of(item(3L, "Marmita grande", "28.00", true)));

        FieldValidationException e = assertThrows(FieldValidationException.class,
                () -> service.registrar("17", pedido()));

        assertEquals(MensagensPedido.ITEM_INDISPONIVEL, e.getMessage());
        verifyNoInteractions(repository, lancamentos);
    }

    @Test
    void precoAlteradoRecusaSemGravar() {
        when(cardapio.listarPorIdsParaPedido(any())).thenReturn(List.of(
                item(3L, "Marmita grande", "30.00", true), item(7L, "Suco natural", "8.00", true)));

        BusinessException e = assertThrows(BusinessException.class, () -> service.registrar("17", pedido()));

        assertEquals(MensagensPedido.PRECO_ALTERADO, e.getMessage());
        verify(repository, never()).proximoNumero(anyLong());
        verify(repository, never()).inserir(any());
        verifyNoInteractions(lancamentos);
    }
}
