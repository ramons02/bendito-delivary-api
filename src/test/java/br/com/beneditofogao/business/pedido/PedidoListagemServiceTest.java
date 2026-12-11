package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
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
import br.com.beneditofogao.business.dia.EstadoDia;
import br.com.beneditofogao.business.dia.IDiaRepository;
import br.com.beneditofogao.business.lancamento.CanalVenda;
import br.com.beneditofogao.business.lancamento.FormaPagamento;
import br.com.beneditofogao.business.lancamento.ILancamentoRepository;
import br.com.beneditofogao.business.lancamento.ILancamentoService;
import br.com.beneditofogao.business.lancamento.LancamentoModel;
import br.com.beneditofogao.business.pedido.IPedidoRepository.PedidoComVenda;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Lista dos pedidos do dia: formato do dia, estado, ordem dos itens e cancelado. */
class PedidoListagemServiceTest {

    private IPedidoValidation validation;
    private IPedidoRepository repository;
    private IItemCardapioRepository cardapio;
    private ILancamentoService lancamentos;
    private DiaLancamentoGuard guard;
    private IDiaRepository dias;
    private ILancamentoRepository lancamentoRepository;
    private PedidoService service;
    private DiaModel dia;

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

        dia = new DiaModel();
        dia.setId(17L);
        dia.setEstado(EstadoDia.EM_ANDAMENTO);
        when(dias.buscarPorId(17L)).thenReturn(Optional.of(dia));
    }

    private static PedidoComVenda pedido(Long id, int numero, String registradoEm, String valor,
                                         String estornadoEm) {
        PedidoModel pedido = new PedidoModel();
        pedido.setId(id);
        pedido.setDiaId(17L);
        pedido.setNumero(numero);
        pedido.setLancamentoId(id + 4000);
        pedido.setCliente("Cliente " + numero);
        pedido.setRegistradoEm(OffsetDateTime.parse(registradoEm));
        LancamentoModel venda = new LancamentoModel();
        venda.setId(id + 4000);
        venda.setDiaId(17L);
        venda.setValor(new BigDecimal(valor));
        venda.setCanal(CanalVenda.IFOOD);
        venda.setFormaPagamento(FormaPagamento.PIX);
        venda.setEstornadoEm(estornadoEm == null ? null : OffsetDateTime.parse(estornadoEm));
        return new PedidoComVenda(pedido, venda);
    }

    private static ItemPedidoModel item(Long pedidoId, int posicao, String nome, String preco, int quantidade) {
        ItemPedidoModel item = new ItemPedidoModel();
        item.setPedidoId(pedidoId);
        item.setPosicao(posicao);
        item.setItemCardapioId((long) posicao);
        item.setNome(nome);
        item.setPrecoUnitario(new BigDecimal(preco));
        item.setQuantidade(quantidade);
        return item;
    }

    @Test
    void devolveOsPedidosNaOrdemDoRepositorioComOsItensDeCadaUmNaOrdemDaPosicao() {
        when(repository.listarPorDia(17L)).thenReturn(List.of(
                pedido(313L, 2, "2026-12-01T12:50:31-03:00", "20.00", null),
                pedido(312L, 1, "2026-12-01T12:35:09-03:00", "64.00", null)));
        when(repository.listarItensPorPedidos(List.of(313L, 312L))).thenReturn(List.of(
                item(312L, 1, "Marmita grande", "28.00", 2),
                item(312L, 2, "Suco natural", "8.00", 1),
                item(313L, 1, "Marmita pequena", "20.00", 1)));

        PedidosDiaDTO lista = service.listar("17");

        assertEquals(17L, lista.getDiaId());
        assertEquals("EM_ANDAMENTO", lista.getEstado());
        assertEquals(List.of(2, 1), lista.getItens().stream().map(PedidoDTO::getNumero).toList());
        PedidoDTO segundo = lista.getItens().get(0);
        assertEquals("20.00", segundo.getTotal());
        assertEquals(List.of("Marmita pequena"), segundo.getItens().stream().map(ItemPedidoDTO::getNome).toList());
        PedidoDTO primeiro = lista.getItens().get(1);
        assertEquals("64.00", primeiro.getTotal());
        assertEquals("IFOOD", primeiro.getCanal());
        assertEquals("PIX", primeiro.getFormaPagamento());
        assertEquals("2026-12-01T12:35:09-03:00", primeiro.getRegistradoEm());
        assertEquals(List.of("Marmita grande", "Suco natural"),
                primeiro.getItens().stream().map(ItemPedidoDTO::getNome).toList());
        assertEquals("56.00", primeiro.getItens().get(0).getSubtotal());
    }

    @Test
    void oCanceladoVemDoEstornoDaVendaLigada() {
        when(repository.listarPorDia(17L)).thenReturn(List.of(
                pedido(313L, 2, "2026-12-01T12:50:31-03:00", "20.00", "2026-12-01T13:05:00-03:00"),
                pedido(312L, 1, "2026-12-01T12:35:09-03:00", "64.00", null)));
        when(repository.listarItensPorPedidos(anyList())).thenReturn(List.of());

        PedidosDiaDTO lista = service.listar("17");

        assertTrue(lista.getItens().get(0).isCancelado());
        assertEquals("2026-12-01T13:05:00-03:00", lista.getItens().get(0).getCanceladoEm());
        assertEquals("20.00", lista.getItens().get(0).getTotal());
        assertFalse(lista.getItens().get(1).isCancelado());
        assertNull(lista.getItens().get(1).getCanceladoEm());
    }

    @Test
    void diaSemPedidosDevolveListaVaziaSemLerItens() {
        when(repository.listarPorDia(17L)).thenReturn(List.of());

        PedidosDiaDTO lista = service.listar("17");

        assertTrue(lista.getItens().isEmpty());
        verify(repository, never()).listarItensPorPedidos(anyList());
    }

    @Test
    void diaEncerradoDevolveOEstadoEncerrado() {
        dia.setEstado(EstadoDia.ENCERRADO);
        when(repository.listarPorDia(17L)).thenReturn(List.of());

        assertEquals("ENCERRADO", service.listar("17").getEstado());
    }

    @Test
    void diaComZerosAEsquerdaEOMesmoDia() {
        when(repository.listarPorDia(17L)).thenReturn(List.of());

        assertEquals(17L, service.listar("017").getDiaId());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "+17", "-1", " 17", "17 ", "１７", "99999999999999999999", ""})
    void diaComFormatoInvalidoNaoLeNada(String diaId) {
        DiaNaoEncontradoException e = assertThrows(DiaNaoEncontradoException.class, () -> service.listar(diaId));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, e.getMessage());
        verifyNoInteractions(dias, repository);
    }

    @Test
    void diaInexistenteNaoLeOsPedidos() {
        when(dias.buscarPorId(18L)).thenReturn(Optional.empty());

        DiaNaoEncontradoException e = assertThrows(DiaNaoEncontradoException.class, () -> service.listar("18"));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, e.getMessage());
        verifyNoInteractions(repository);
    }

    @Test
    void naoGravaNadaNemPassaPelaGuarda() {
        when(repository.listarPorDia(17L)).thenReturn(List.of(
                pedido(312L, 1, "2026-12-01T12:35:09-03:00", "64.00", null)));
        when(repository.listarItensPorPedidos(anyList())).thenReturn(List.of());

        service.listar("17");

        verifyNoInteractions(guard, validation, cardapio, lancamentos, lancamentoRepository);
        verify(repository, never()).inserir(any());
        verify(repository, never()).inserirItens(anyLong(), anyList());
        verify(repository, never()).proximoNumero(anyLong());
    }

    @Test
    void aListaEstaEmTransacaoSomenteDeLeituraComRepeatableRead() throws NoSuchMethodException {
        Method listar = PedidoService.class.getMethod("listar", String.class);
        Transactional transacao = listar.getAnnotation(Transactional.class);

        assertTrue(transacao.readOnly());
        assertEquals(Isolation.REPEATABLE_READ, transacao.isolation());
    }
}
