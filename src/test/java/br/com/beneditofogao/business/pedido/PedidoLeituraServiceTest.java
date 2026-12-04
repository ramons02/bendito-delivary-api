package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.business.cardapio.IItemCardapioRepository;
import br.com.beneditofogao.business.dia.DiaLancamentoGuard;
import br.com.beneditofogao.business.dia.DiaMensagens;
import br.com.beneditofogao.business.dia.DiaModel;
import br.com.beneditofogao.business.dia.DiaNaoEncontradoException;
import br.com.beneditofogao.business.dia.IDiaRepository;
import br.com.beneditofogao.business.lancamento.CanalVenda;
import br.com.beneditofogao.business.lancamento.FormaPagamento;
import br.com.beneditofogao.business.lancamento.ILancamentoRepository;
import br.com.beneditofogao.business.lancamento.ILancamentoService;
import br.com.beneditofogao.business.lancamento.LancamentoModel;
import br.com.beneditofogao.business.lancamento.LancamentoTipo;
import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Leitura de um pedido do dia: ordem das verificações, cancelado e ausência de escrita. */
class PedidoLeituraServiceTest {

    private static final String REGISTRADO_EM = "2026-12-01T12:35:09-03:00";

    private IPedidoValidation validation;
    private IPedidoRepository repository;
    private IItemCardapioRepository cardapio;
    private ILancamentoService lancamentos;
    private DiaLancamentoGuard guard;
    private IDiaRepository dias;
    private ILancamentoRepository lancamentoRepository;
    private PedidoService service;
    private LancamentoModel venda;

    @BeforeEach
    void preparar() {
        validation = mock(IPedidoValidation.class);
        repository = mock(IPedidoRepository.class);
        cardapio = mock(IItemCardapioRepository.class);
        lancamentos = mock(ILancamentoService.class);
        guard = mock(DiaLancamentoGuard.class);
        dias = mock(IDiaRepository.class);
        lancamentoRepository = mock(ILancamentoRepository.class);
        service = new PedidoService(validation, repository, cardapio, lancamentos, guard, new PedidoMapper(),
                dias, lancamentoRepository);

        DiaModel dia = new DiaModel();
        dia.setId(17L);
        when(dias.buscarPorId(17L)).thenReturn(Optional.of(dia));
        when(repository.buscarPorIdNoDia(312L, 17L)).thenReturn(Optional.of(pedido()));
        venda = venda();
        when(lancamentoRepository.buscarPorIdNoDia(4821L, 17L)).thenReturn(Optional.of(venda));
    }

    private static PedidoModel pedido() {
        PedidoModel pedido = new PedidoModel();
        pedido.setId(312L);
        pedido.setDiaId(17L);
        pedido.setNumero(4);
        pedido.setLancamentoId(4821L);
        pedido.setCliente("Maria");
        pedido.setTelefone("91988887777");
        pedido.setObservacao("sem pimenta");
        pedido.setRegistradoEm(OffsetDateTime.parse(REGISTRADO_EM));
        pedido.setItens(List.of(item(1, 3L, "Marmita grande", "28.00", 2), item(2, 7L, "Suco natural", "8.00", 1)));
        return pedido;
    }

    private static ItemPedidoModel item(int posicao, Long itemCardapioId, String nome, String preco, int quantidade) {
        ItemPedidoModel item = new ItemPedidoModel();
        item.setPosicao(posicao);
        item.setItemCardapioId(itemCardapioId);
        item.setNome(nome);
        item.setPrecoUnitario(new BigDecimal(preco));
        item.setQuantidade(quantidade);
        return item;
    }

    private static LancamentoModel venda() {
        LancamentoModel venda = new LancamentoModel();
        venda.setId(4821L);
        venda.setDiaId(17L);
        venda.setTipo(LancamentoTipo.VENDA);
        venda.setValor(new BigDecimal("64.00"));
        venda.setCanal(CanalVenda.WHATSAPP_BALCAO);
        venda.setFormaPagamento(FormaPagamento.DINHEIRO);
        venda.setValorRecebido(new BigDecimal("100.00"));
        venda.setTroco(new BigDecimal("36.00"));
        venda.setRegistradoEm(OffsetDateTime.parse(REGISTRADO_EM));
        return venda;
    }

    @Test
    void segueAOrdemDoContrato() {
        service.buscar("17", "312");

        InOrder ordem = inOrder(dias, repository, lancamentoRepository);
        ordem.verify(dias).buscarPorId(17L);
        ordem.verify(repository).buscarPorIdNoDia(312L, 17L);
        ordem.verify(lancamentoRepository).buscarPorIdNoDia(4821L, 17L);
    }

    @Test
    void montaOPedidoComOsValoresDaVendaEOsItensNaOrdem() {
        PedidoDTO lido = service.buscar("17", "312");

        assertEquals(312L, lido.getId());
        assertEquals(17L, lido.getDiaId());
        assertEquals(4, lido.getNumero());
        assertEquals(REGISTRADO_EM, lido.getRegistradoEm());
        assertEquals("Maria", lido.getCliente());
        assertEquals("91988887777", lido.getTelefone());
        assertEquals("sem pimenta", lido.getObservacao());
        assertEquals("WHATSAPP_BALCAO", lido.getCanal());
        assertEquals("DINHEIRO", lido.getFormaPagamento());
        assertEquals("64.00", lido.getTotal());
        assertEquals("100.00", lido.getValorRecebido());
        assertEquals("36.00", lido.getTroco());
        assertEquals(4821L, lido.getLancamentoId());
        assertEquals(2, lido.getItens().size());
        assertEquals("Marmita grande", lido.getItens().get(0).getNome());
        assertEquals("28.00", lido.getItens().get(0).getPrecoUnitario());
        assertEquals("56.00", lido.getItens().get(0).getSubtotal());
        assertEquals("Suco natural", lido.getItens().get(1).getNome());
        assertEquals("8.00", lido.getItens().get(1).getSubtotal());
    }

    @Test
    void semEstornoNaoEstaCancelado() {
        PedidoDTO lido = service.buscar("17", "312");

        assertFalse(lido.isCancelado());
        assertNull(lido.getCanceladoEm());
    }

    @Test
    void comEstornoEstaCanceladoNoMomentoDoEstorno() {
        venda.setEstornadoEm(OffsetDateTime.parse("2026-12-01T13:02:44-03:00"));

        PedidoDTO lido = service.buscar("17", "312");

        assertTrue(lido.isCancelado());
        assertEquals("2026-12-01T13:02:44-03:00", lido.getCanceladoEm());
        assertEquals("64.00", lido.getTotal());
    }

    @Test
    void diaComZerosAEsquerdaEPedidoComZerosAEsquerdaSaoAceitos() {
        assertEquals(312L, service.buscar("0017", "0312").getId());
        assertEquals(312L, service.buscar("17", "0312").getId());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "+17", "-1", " 17", "１７", "99999999999999999999", ""})
    void diaComFormatoInvalidoNaoLeNada(String diaId) {
        DiaNaoEncontradoException e = assertThrows(DiaNaoEncontradoException.class,
                () -> service.buscar(diaId, "312"));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, e.getMessage());
        verifyNoInteractions(dias, repository, lancamentoRepository);
    }

    @Test
    void diaInexistenteNaoLeOPedido() {
        when(dias.buscarPorId(18L)).thenReturn(Optional.empty());

        EntidadeNaoEncontradaException e = assertThrows(EntidadeNaoEncontradaException.class,
                () -> service.buscar("18", "312"));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, e.getMessage());
        verifyNoInteractions(repository, lancamentoRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "+3", "-1", " 312", "3 12", "３１２", "99999999999999999999", ""})
    void pedidoComFormatoInvalidoNaoLeAVenda(String pedidoId) {
        PedidoNaoEncontradoException e = assertThrows(PedidoNaoEncontradoException.class,
                () -> service.buscar("17", pedidoId));

        assertEquals(MensagensPedido.PEDIDO_NAO_ENCONTRADO, e.getMessage());
        verify(repository, never()).buscarPorIdNoDia(anyLong(), anyLong());
        verifyNoInteractions(lancamentoRepository);
    }

    @Test
    void pedidoInexistenteOuDeOutroDiaNaoLeAVenda() {
        when(repository.buscarPorIdNoDia(999L, 17L)).thenReturn(Optional.empty());

        PedidoNaoEncontradoException e = assertThrows(PedidoNaoEncontradoException.class,
                () -> service.buscar("17", "999"));

        assertEquals("Pedido não encontrado.", e.getMessage());
        verifyNoInteractions(lancamentoRepository);
    }

    @Test
    void naoGravaNadaNemPassaPelaGuarda() {
        service.buscar("17", "312");

        verifyNoInteractions(guard, validation, cardapio, lancamentos);
        verify(repository, never()).inserir(any());
        verify(repository, never()).inserirItens(anyLong(), anyList());
        verify(repository, never()).proximoNumero(anyLong());
        verify(lancamentoRepository, never()).inserir(any());
        verify(lancamentoRepository, never()).marcarEstornado(anyLong(), anyLong(), any());
    }

    @Test
    void aLeituraEstaEmTransacaoSomenteDeLeituraComRepeatableRead() throws NoSuchMethodException {
        Method buscar = PedidoService.class.getMethod("buscar", String.class, String.class);
        Transactional transacao = buscar.getAnnotation(Transactional.class);

        assertTrue(transacao.readOnly());
        assertEquals(Isolation.REPEATABLE_READ, transacao.isolation());
    }
}
