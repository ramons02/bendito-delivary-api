package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.business.lancamento.ILancamentoService;
import br.com.beneditofogao.business.lancamento.LancamentoDTO;
import br.com.beneditofogao.business.lancamento.LancamentoService;
import br.com.beneditofogao.business.lancamento.MovimentacoesDiaDTO;
import br.com.beneditofogao.business.pedido.IItensVendidosService;
import br.com.beneditofogao.business.pedido.ItemVendido;
import br.com.beneditofogao.business.pedido.ItensVendidosService;
import br.com.beneditofogao.business.pedido.RelacaoItensVendidos;
import br.com.beneditofogao.core.exceptions.BusinessException;
import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@ExtendWith(MockitoExtension.class)
class DetalheDiaServiceTest {

    @Mock IDiaRepository diaRepository;
    @Mock IResumoDiaService resumoService;
    @Mock IDetalheDiaRepository repository;
    @Mock ILancamentoService lancamentoService;
    @Mock IItensVendidosService itensVendidosService;

    DetalheDiaService service;

    @BeforeEach
    void preparar() {
        service = new DetalheDiaService(diaRepository, resumoService, repository, lancamentoService,
                itensVendidosService, new DetalheDiaMapper());
    }

    private static DiaModel dia(Long id, EstadoDia estado) {
        DiaModel dia = new DiaModel();
        dia.setId(id);
        dia.setDataInicio(LocalDate.of(2026, 12, 1));
        dia.setHoraInicio(LocalTime.of(8, 15));
        dia.setEstado(estado);
        if (estado == EstadoDia.ENCERRADO) {
            dia.setEncerradoEm(OffsetDateTime.of(2026, 12, 1, 22, 40, 12, 345_000_000, ZoneOffset.ofHours(-3)));
        }
        dia.setAtivo(true);
        return dia;
    }

    private static ResumoDiaDTO resumo(Long id) {
        return new ResumoDiaDTO(id, "ENCERRADO", "2026-12-01", "08:15:00", "100.00", "45.00", "55.00",
                "150.00", List.of(), "250.00", "50.00", "15.00", "200.00", false, false);
    }

    private static LancamentoDTO lancamento(long id, boolean estornado) {
        LancamentoDTO dto = new LancamentoDTO();
        dto.setId(id);
        dto.setDiaId(17L);
        dto.setTipo("VENDA");
        dto.setValor("10.00");
        dto.setEstornado(estornado);
        dto.setEstornadoEm(estornado ? "2026-12-02T00:10:00-03:00" : null);
        return dto;
    }

    private static FechamentoValores fechamento(String troco, String esperado, String contado, String diferenca) {
        return new FechamentoValores(new BigDecimal(troco), new BigDecimal(esperado), new BigDecimal(contado),
                new BigDecimal(diferenca));
    }

    private void diaEncerrado(Long id, FechamentoValores valores, List<LancamentoDTO> movimentacoes) {
        when(diaRepository.buscarPorId(id)).thenReturn(Optional.of(dia(id, EstadoDia.ENCERRADO)));
        when(resumoService.obterResumo(id.toString())).thenReturn(resumo(id));
        when(repository.buscarFechamento(id)).thenReturn(valores);
        when(lancamentoService.listar(id.toString()))
                .thenReturn(new MovimentacoesDiaDTO(id, "ENCERRADO", movimentacoes));
        when(itensVendidosService.listarPorDia(id)).thenReturn(RelacaoItensVendidos.vazia());
        when(repository.listarPedidos(id)).thenReturn(List.of());
    }

    @Test
    void devolveODetalheDoDiaEncerradoComTodasAsPartes() {
        ResumoDiaDTO resumo = resumo(17L);
        List<LancamentoDTO> movimentacoes = List.of(lancamento(2, true), lancamento(1, false));
        diaEncerrado(17L, fechamento("50.00", "105.00", "110.00", "5.00"), movimentacoes);
        when(resumoService.obterResumo("17")).thenReturn(resumo);

        DetalheDiaDTO detalhe = service.obterDetalhe("17");

        assertEquals(17L, detalhe.diaId());
        assertEquals("ENCERRADO", detalhe.estado());
        assertEquals("2026-12-01", detalhe.dataInicio());
        assertEquals("08:15:00", detalhe.horaInicio());
        assertEquals("2026-12-01T22:40:12-03:00", detalhe.encerradoEm());
        assertSame(resumo, detalhe.resumo());
        assertEquals(new FechamentoDetalheDTO("50.00", "105.00", "110.00", "5.00", "SOBRA"), detalhe.fechamento());
        assertEquals(movimentacoes, detalhe.movimentacoes());
        assertTrue(detalhe.movimentacoes().get(0).isEstornado());
        assertEquals(List.of(), detalhe.itensVendidos());
        assertEquals(new ItensVendidosTotalDTO(0, "0.00"), detalhe.itensVendidosTotal());
        assertEquals(List.of(), detalhe.pedidos());
    }

    @Test
    void conferenciasNaOrdemDoContrato() {
        diaEncerrado(17L, fechamento("0", "0", "0", "0"), List.of());

        service.obterDetalhe("17");

        InOrder ordem = inOrder(diaRepository, resumoService, repository, lancamentoService, itensVendidosService);
        ordem.verify(diaRepository).buscarPorId(17L);
        ordem.verify(resumoService).obterResumo("17");
        ordem.verify(repository).buscarFechamento(17L);
        ordem.verify(lancamentoService).listar("17");
        ordem.verify(itensVendidosService).listarPorDia(17L);
        ordem.verify(repository).listarPedidos(17L);
    }

    @ParameterizedTest
    @CsvSource({
            "5.00, SOBRA",
            "0.01, SOBRA",
            "-5.00, FALTA",
            "-0.01, FALTA",
            "0.00, EXATO",
            "0, EXATO"})
    void situacaoPeloSinalDaDiferenca(String diferenca, String situacao) {
        diaEncerrado(17L, fechamento("50.00", "105.00", "110.00", diferenca), List.of());

        FechamentoDetalheDTO fechamento = service.obterDetalhe("17").fechamento();

        assertEquals(situacao, fechamento.situacao());
        assertEquals(new BigDecimal(diferenca).setScale(2).toPlainString(), fechamento.diferenca());
    }

    @Test
    void faltaSaiComSinalDeMenosEDuasCasas() {
        diaEncerrado(17L, fechamento("50", "105", "100", "-5"), List.of());

        assertEquals(new FechamentoDetalheDTO("50.00", "105.00", "100.00", "-5.00", "FALTA"),
                service.obterDetalhe("17").fechamento());
    }

    @Test
    void trocoDeixadoEmBrancoSaiComoZero() {
        diaEncerrado(17L, fechamento("0", "55.00", "55.00", "0.00"), List.of());

        FechamentoDetalheDTO fechamento = service.obterDetalhe("17").fechamento();

        assertEquals("0.00", fechamento.trocoInicial());
        assertEquals("EXATO", fechamento.situacao());
    }

    @Test
    void diaSemConferenciaTemOFechamentoTodoNulo() {
        diaEncerrado(17L, FechamentoValores.semConferencia(), List.of());

        DetalheDiaDTO detalhe = service.obterDetalhe("17");

        assertEquals(new FechamentoDetalheDTO(null, null, null, null, null), detalhe.fechamento());
        assertEquals(17L, detalhe.resumo().diaId());
    }

    @Test
    void semPedidosAsListasVemVaziasEOTotalZerado() {
        diaEncerrado(17L, fechamento("0", "0", "0", "0"), List.of());

        DetalheDiaDTO detalhe = service.obterDetalhe("17");

        assertTrue(detalhe.pedidos().isEmpty());
        assertTrue(detalhe.itensVendidos().isEmpty());
        assertTrue(detalhe.movimentacoes().isEmpty());
        assertEquals(0, detalhe.itensVendidosTotal().quantidade());
        assertEquals("0.00", detalhe.itensVendidosTotal().valor());
    }

    @Test
    void itensVendidosEPedidosVemDasLeiturasNaOrdemRecebidaComOTotalPronto() {
        diaEncerrado(17L, fechamento("0", "0", "0", "0"), List.of());
        when(itensVendidosService.listarPorDia(17L)).thenReturn(new RelacaoItensVendidos(List.of(
                new ItemVendido("Marmita grande", 2, new BigDecimal("56")),
                new ItemVendido("Marmita pequena", 1, new BigDecimal("20.00"))), 3, new BigDecimal("76")));
        List<PedidoDetalheDTO> pedidos = List.of(
                new PedidoDetalheDTO(3L, 3, "2026-12-01T12:10:00-03:00", "Carla", 1, "PIX", "28.00", true),
                new PedidoDetalheDTO(1L, 1, "2026-12-01T12:00:00-03:00", "Ana", 2, "PIX", "56.00", false));
        when(repository.listarPedidos(17L)).thenReturn(pedidos);

        DetalheDiaDTO detalhe = service.obterDetalhe("17");

        assertEquals(List.of(new ItemVendidoDetalheDTO("Marmita grande", 2, "56.00"),
                new ItemVendidoDetalheDTO("Marmita pequena", 1, "20.00")), detalhe.itensVendidos());
        assertEquals(new ItensVendidosTotalDTO(3, "76.00"), detalhe.itensVendidosTotal());
        assertEquals(pedidos, detalhe.pedidos());
    }

    @Test
    void relacaoDeItensVendidosParticipaDaTransacaoDoDetalhe() throws Exception {
        Transactional relacao = ItensVendidosService.class.getMethod("listarPorDia", Long.class)
                .getAnnotation(Transactional.class);

        assertEquals(Propagation.REQUIRED, relacao.propagation());
        assertEquals(Isolation.REPEATABLE_READ, relacao.isolation());
        assertTrue(relacao.readOnly());
    }

    @Test
    void zerosAEsquerdaSaoODia17() {
        when(diaRepository.buscarPorId(17L)).thenReturn(Optional.of(dia(17L, EstadoDia.ENCERRADO)));
        when(resumoService.obterResumo(anyString())).thenReturn(resumo(17L));
        when(repository.buscarFechamento(17L)).thenReturn(FechamentoValores.semConferencia());
        when(lancamentoService.listar(anyString())).thenReturn(new MovimentacoesDiaDTO(17L, "ENCERRADO", List.of()));
        when(itensVendidosService.listarPorDia(17L)).thenReturn(RelacaoItensVendidos.vazia());
        when(repository.listarPedidos(17L)).thenReturn(List.of());

        assertEquals(17L, service.obterDetalhe("017").diaId());
        verify(diaRepository).buscarPorId(17L);
    }

    @Test
    void diaInexistenteResponde404SemLerMaisNada() {
        when(diaRepository.buscarPorId(99L)).thenReturn(Optional.empty());

        EntidadeNaoEncontradaException ex = assertThrows(EntidadeNaoEncontradaException.class,
                () -> service.obterDetalhe("99"));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, ex.getMessage());
        verifyNoInteractions(resumoService, repository, lancamentoService, itensVendidosService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "atual", "+17", "-1", " 17", "17 ", "", "1.5", "١٧", "１７",
            "99999999999999999999", "9223372036854775808"})
    void formatoInvalidoResponde404SemLerODia(String diaId) {
        EntidadeNaoEncontradaException ex = assertThrows(EntidadeNaoEncontradaException.class,
                () -> service.obterDetalhe(diaId));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, ex.getMessage());
        verifyNoInteractions(diaRepository, resumoService, repository, lancamentoService, itensVendidosService);
    }

    @Test
    void diaNuloResponde404() {
        assertThrows(EntidadeNaoEncontradaException.class, () -> service.obterDetalhe(null));
        verifyNoInteractions(diaRepository);
    }

    @Test
    void diaEmAndamentoResponde422SemChamarOResumoNemAListagem() {
        when(diaRepository.buscarPorId(18L)).thenReturn(Optional.of(dia(18L, EstadoDia.EM_ANDAMENTO)));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.obterDetalhe("18"));

        assertEquals(DiaMensagens.DIA_NAO_ENCERRADO, ex.getMessage());
        verifyNoInteractions(resumoService, repository, lancamentoService, itensVendidosService);
    }

    @Test
    void naoGravaNada() {
        diaEncerrado(17L, fechamento("0", "0", "0", "0"), List.of());

        service.obterDetalhe("17");

        verify(diaRepository, never()).encerrar(any());
        verify(diaRepository, never()).inserirNovoDia(any());
        verify(lancamentoService, never()).estornar(anyString(), anyString());
    }

    @Test
    void transacaoSomenteLeituraRepeatableReadAbertaNoPontoDeEntrada() throws Exception {
        Method metodo = DetalheDiaService.class.getMethod("obterDetalhe", String.class);
        Transactional transacao = metodo.getAnnotation(Transactional.class);

        assertTrue(transacao.readOnly());
        assertEquals(Isolation.REPEATABLE_READ, transacao.isolation());
        assertEquals(Propagation.REQUIRED, transacao.propagation());
    }

    @Test
    void resumoEListagemParticipamDaTransacaoSemAbrirOutra() throws Exception {
        Transactional resumo = ResumoDiaService.class.getMethod("obterResumo", String.class)
                .getAnnotation(Transactional.class);
        Transactional listagem = LancamentoService.class
                .getMethod("listar", String.class).getAnnotation(Transactional.class);

        assertEquals(Propagation.REQUIRED, resumo.propagation());
        assertEquals(Propagation.REQUIRED, listagem.propagation());
        assertEquals(Isolation.REPEATABLE_READ, resumo.isolation());
        assertEquals(Isolation.REPEATABLE_READ, listagem.isolation());
    }

    @Test
    void encerradoEmSemNanossegundos() {
        diaEncerrado(17L, FechamentoValores.semConferencia(), List.of());

        assertEquals("2026-12-01T22:40:12-03:00", service.obterDetalhe("17").encerradoEm());
    }

    @Test
    void diaSemEncerradoEmNaoQuebra() {
        DiaModel dia = dia(17L, EstadoDia.ENCERRADO);
        dia.setEncerradoEm(null);
        when(diaRepository.buscarPorId(17L)).thenReturn(Optional.of(dia));
        when(resumoService.obterResumo("17")).thenReturn(resumo(17L));
        when(repository.buscarFechamento(17L)).thenReturn(FechamentoValores.semConferencia());
        when(lancamentoService.listar("17")).thenReturn(new MovimentacoesDiaDTO(17L, "ENCERRADO", List.of()));
        when(itensVendidosService.listarPorDia(17L)).thenReturn(RelacaoItensVendidos.vazia());
        when(repository.listarPedidos(17L)).thenReturn(List.of());

        assertNull(service.obterDetalhe("17").encerradoEm());
    }
}
