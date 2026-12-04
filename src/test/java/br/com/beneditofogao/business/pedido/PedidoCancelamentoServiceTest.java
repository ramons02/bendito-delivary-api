package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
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
import br.com.beneditofogao.core.exceptions.BusinessException;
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

/** Cancelamento do pedido: ordem das verificações, estorno da venda ligada e pedido devolvido. */
class PedidoCancelamentoServiceTest {

    private static final String ESTORNADO_EM = "2026-12-01T13:05:00-03:00";
    private static final String DIA_ENCERRADO =
            "Este dia está encerrado e não aceita lançamentos. A tela foi atualizada para o dia em andamento.";

    private IPedidoValidation validation;
    private IPedidoRepository repository;
    private IItemCardapioRepository cardapio;
    private ILancamentoService lancamentos;
    private DiaLancamentoGuard guard;
    private IDiaRepository dias;
    private ILancamentoRepository lancamentoRepository;
    private PedidoService service;
    private LancamentoModel vendaAntes;
    private LancamentoModel vendaDepois;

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
        when(guard.validar("17")).thenReturn(dia);
        when(repository.buscarPorIdNoDia(313L, 17L)).thenReturn(Optional.of(pedido()), Optional.of(pedido()));
        vendaAntes = venda(null);
        vendaDepois = venda(ESTORNADO_EM);
        when(lancamentoRepository.buscarPorIdNoDia(4830L, 17L))
                .thenReturn(Optional.of(vendaAntes), Optional.of(vendaDepois));
    }

    private static PedidoModel pedido() {
        PedidoModel pedido = new PedidoModel();
        pedido.setId(313L);
        pedido.setDiaId(17L);
        pedido.setNumero(2);
        pedido.setLancamentoId(4830L);
        pedido.setCliente("Bruno");
        pedido.setRegistradoEm(OffsetDateTime.parse("2026-12-01T12:50:31-03:00"));
        ItemPedidoModel item = new ItemPedidoModel();
        item.setPosicao(1);
        item.setItemCardapioId(4L);
        item.setNome("Marmita pequena");
        item.setPrecoUnitario(new BigDecimal("20.00"));
        item.setQuantidade(1);
        pedido.setItens(List.of(item));
        return pedido;
    }

    private static LancamentoModel venda(String estornadoEm) {
        LancamentoModel venda = new LancamentoModel();
        venda.setId(4830L);
        venda.setDiaId(17L);
        venda.setTipo(LancamentoTipo.VENDA);
        venda.setValor(new BigDecimal("20.00"));
        venda.setCanal(CanalVenda.TELEFONE);
        venda.setFormaPagamento(FormaPagamento.DINHEIRO);
        venda.setValorRecebido(new BigDecimal("20.00"));
        venda.setTroco(new BigDecimal("0.00"));
        venda.setEstornadoEm(estornadoEm == null ? null : OffsetDateTime.parse(estornadoEm));
        return venda;
    }

    @Test
    void segueAOrdemDoContratoEEstornaAVendaLigada() {
        service.cancelar("17", "313");

        InOrder ordem = inOrder(dias, guard, repository, lancamentoRepository, lancamentos);
        ordem.verify(dias).buscarPorId(17L);
        ordem.verify(guard).validar("17");
        ordem.verify(repository).buscarPorIdNoDia(313L, 17L);
        ordem.verify(lancamentoRepository).buscarPorIdNoDia(4830L, 17L);
        ordem.verify(lancamentos).estornar("17", "4830");
        ordem.verify(repository).buscarPorIdNoDia(313L, 17L);
        ordem.verify(lancamentoRepository).buscarPorIdNoDia(4830L, 17L);
    }

    @Test
    void devolveOPedidoLidoDeNovoJaCancelado() {
        PedidoDTO cancelado = service.cancelar("17", "313");

        assertTrue(cancelado.isCancelado());
        assertEquals(ESTORNADO_EM, cancelado.getCanceladoEm());
        assertEquals(313L, cancelado.getId());
        assertEquals(2, cancelado.getNumero());
        assertEquals("20.00", cancelado.getTotal());
        assertEquals("DINHEIRO", cancelado.getFormaPagamento());
        assertEquals(4830L, cancelado.getLancamentoId());
        assertEquals("Marmita pequena", cancelado.getItens().get(0).getNome());
        verify(repository, times(2)).buscarPorIdNoDia(313L, 17L);
    }

    @Test
    void zerosAEsquerdaSaoAceitos() {
        assertTrue(service.cancelar("017", "0313").isCancelado());
        verify(lancamentos).estornar("17", "4830");
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "+17", "-1", " 17", "１７", "99999999999999999999", ""})
    void diaComFormatoInvalidoNaoChamaAGuarda(String diaId) {
        DiaNaoEncontradoException e = assertThrows(DiaNaoEncontradoException.class,
                () -> service.cancelar(diaId, "313"));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, e.getMessage());
        verifyNoInteractions(dias, guard, repository, lancamentoRepository, lancamentos);
    }

    @Test
    void diaInexistenteNaoChamaAGuarda() {
        when(dias.buscarPorId(18L)).thenReturn(Optional.empty());

        DiaNaoEncontradoException e = assertThrows(DiaNaoEncontradoException.class,
                () -> service.cancelar("18", "313"));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, e.getMessage());
        verifyNoInteractions(guard, repository, lancamentoRepository, lancamentos);
    }

    @Test
    void recusaDaGuardaNaoLeOPedido() {
        when(guard.validar("17")).thenThrow(new BusinessException(DIA_ENCERRADO));

        BusinessException e = assertThrows(BusinessException.class, () -> service.cancelar("17", "abc"));

        assertEquals(DIA_ENCERRADO, e.getMessage());
        verifyNoInteractions(repository, lancamentoRepository, lancamentos);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "+3", "-1", " 313", "３１３", "99999999999999999999", ""})
    void pedidoComFormatoInvalidoNaoLeAVenda(String pedidoId) {
        PedidoNaoEncontradoException e = assertThrows(PedidoNaoEncontradoException.class,
                () -> service.cancelar("17", pedidoId));

        assertEquals(MensagensPedido.PEDIDO_NAO_ENCONTRADO, e.getMessage());
        verify(guard).validar("17");
        verify(repository, never()).buscarPorIdNoDia(anyLong(), anyLong());
        verifyNoInteractions(lancamentoRepository, lancamentos);
    }

    @Test
    void pedidoInexistenteOuDeOutroDiaNaoEstorna() {
        when(repository.buscarPorIdNoDia(999L, 17L)).thenReturn(Optional.empty());

        PedidoNaoEncontradoException e = assertThrows(PedidoNaoEncontradoException.class,
                () -> service.cancelar("17", "999"));

        assertEquals("Pedido não encontrado.", e.getMessage());
        verifyNoInteractions(lancamentoRepository, lancamentos);
    }

    @Test
    void pedidoJaCanceladoNaoChamaOEstorno() {
        when(lancamentoRepository.buscarPorIdNoDia(4830L, 17L)).thenReturn(Optional.of(venda(ESTORNADO_EM)));

        BusinessException e = assertThrows(BusinessException.class, () -> service.cancelar("17", "313"));

        assertEquals("Este pedido já foi cancelado.", e.getMessage());
        verify(lancamentos, never()).estornar(anyString(), anyString());
    }

    @Test
    void recusaInternaDoEstornoSobeParaDesfazerATransacao() {
        when(lancamentos.estornar("17", "4830"))
                .thenThrow(new BusinessException("Esta movimentação já foi estornada."));

        assertThrows(BusinessException.class, () -> service.cancelar("17", "313"));
        verify(repository, times(1)).buscarPorIdNoDia(313L, 17L);
    }

    @Test
    void oCancelamentoAbreATransacaoDeEscrita() throws NoSuchMethodException {
        Method cancelar = PedidoService.class.getMethod("cancelar", String.class, String.class);
        Transactional transacao = cancelar.getAnnotation(Transactional.class);

        assertFalse(transacao.readOnly());
        assertEquals(Isolation.DEFAULT, transacao.isolation());
    }
}
