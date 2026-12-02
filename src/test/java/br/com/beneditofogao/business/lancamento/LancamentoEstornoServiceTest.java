package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.business.dia.DiaLancamentoGuard;
import br.com.beneditofogao.business.dia.DiaMensagens;
import br.com.beneditofogao.business.dia.DiaModel;
import br.com.beneditofogao.business.dia.EstadoDia;
import br.com.beneditofogao.business.dia.IDiaRepository;
import br.com.beneditofogao.core.exceptions.BusinessException;
import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;

class LancamentoEstornoServiceTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-01T15:41:17.450Z"), FUSO);
    private static final OffsetDateTime INSTANTE = OffsetDateTime.parse("2026-12-01T12:41:17-03:00");

    private ILancamentoRepository repository;
    private IDiaRepository diaRepository;
    private DiaLancamentoGuard guard;
    private LancamentoService service;
    private DiaModel dia;

    @BeforeEach
    void preparar() {
        repository = mock(ILancamentoRepository.class);
        diaRepository = mock(IDiaRepository.class);
        guard = mock(DiaLancamentoGuard.class);
        service = new LancamentoService(repository, new LancamentoMapper(), new LancamentoValidation(),
                guard, RELOGIO, diaRepository);
        dia = new DiaModel();
        dia.setId(17L);
        dia.setEstado(EstadoDia.EM_ANDAMENTO);
        when(diaRepository.buscarPorId(17L)).thenReturn(Optional.of(dia));
        when(guard.validar("17")).thenReturn(dia);
    }

    private static LancamentoModel venda(OffsetDateTime estornadoEm) {
        LancamentoModel m = new LancamentoModel();
        m.setId(4823L);
        m.setDiaId(17L);
        m.setTipo(LancamentoTipo.VENDA);
        m.setValor(new BigDecimal("40.00"));
        m.setCanal(CanalVenda.IFOOD);
        m.setFormaPagamento(FormaPagamento.PIX);
        m.setOrigem(OrigemLancamento.MANUAL);
        m.setRegistradoEm(OffsetDateTime.parse("2026-12-01T11:40:02-03:00"));
        m.setEstornadoEm(estornadoEm);
        m.setAtivo(true);
        return m;
    }

    @Test
    void gravaOEstornoComOHorarioDoRelogioEDevolveOLancamentoEstornado() {
        when(repository.buscarPorIdNoDia(4823L, 17L)).thenReturn(Optional.of(venda(null)));
        when(repository.marcarEstornado(4823L, 17L, INSTANTE)).thenReturn(1);

        LancamentoDTO resposta = service.estornar("17", "4823");

        assertTrue(resposta.isEstornado());
        assertEquals("2026-12-01T12:41:17-03:00", resposta.getEstornadoEm());
        assertEquals("2026-12-01T11:40:02-03:00", resposta.getRegistradoEm());
        assertEquals("40.00", resposta.getValor());
        assertEquals("PIX", resposta.getFormaPagamento());
        verify(repository).marcarEstornado(4823L, 17L, INSTANTE);
        verify(repository, never()).inserir(any());
    }

    @Test
    void segueAOrdemDoContrato() {
        when(repository.buscarPorIdNoDia(4823L, 17L)).thenReturn(Optional.of(venda(null)));
        when(repository.marcarEstornado(4823L, 17L, INSTANTE)).thenReturn(1);

        service.estornar("017", "04823");

        InOrder ordem = inOrder(diaRepository, guard, repository);
        ordem.verify(diaRepository).buscarPorId(17L);
        ordem.verify(guard).validar("17");
        ordem.verify(repository).buscarPorIdNoDia(4823L, 17L);
        ordem.verify(repository).marcarEstornado(4823L, 17L, INSTANTE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "+17", "-17", " 17", "99999999999999999999"})
    void diaDeFormatoInvalidoViraDiaNaoEncontradoSemChamarAGuarda(String diaId) {
        var erro = assertThrows(EntidadeNaoEncontradaException.class, () -> service.estornar(diaId, "4823"));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, erro.getMessage());
        verifyNoInteractions(guard);
        verifyNoInteractions(repository);
    }

    @Test
    void diaInexistenteViraDiaNaoEncontradoSemChamarAGuarda() {
        when(diaRepository.buscarPorId(999L)).thenReturn(Optional.empty());

        var erro = assertThrows(EntidadeNaoEncontradaException.class, () -> service.estornar("999", "4823"));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, erro.getMessage());
        verifyNoInteractions(guard);
        verifyNoInteractions(repository);
    }

    @Test
    void diaEncerradoERecusadoPelaGuardaSemLerOLancamento() {
        when(guard.validar("17")).thenThrow(new BusinessException(DiaMensagens.DIA_ENCERRADO));

        var erro = assertThrows(BusinessException.class, () -> service.estornar("17", "abc"));

        assertEquals(DiaMensagens.DIA_ENCERRADO, erro.getMessage());
        verifyNoInteractions(repository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "+5", "-5", " 5", "99999999999999999999"})
    void lancamentoDeFormatoInvalidoViraMovimentacaoNaoEncontrada(String lancamentoId) {
        var erro = assertThrows(EntidadeNaoEncontradaException.class,
                () -> service.estornar("17", lancamentoId));

        assertEquals(MensagensLancamento.MOVIMENTACAO_NAO_ENCONTRADA, erro.getMessage());
        verify(repository, never()).buscarPorIdNoDia(anyLong(), anyLong());
        verify(repository, never()).marcarEstornado(anyLong(), anyLong(), any());
    }

    @Test
    void lancamentoInexistenteOuDeOutroDiaViraMovimentacaoNaoEncontrada() {
        when(repository.buscarPorIdNoDia(4823L, 17L)).thenReturn(Optional.empty());

        var erro = assertThrows(EntidadeNaoEncontradaException.class, () -> service.estornar("17", "4823"));

        assertEquals(MensagensLancamento.MOVIMENTACAO_NAO_ENCONTRADA, erro.getMessage());
        verify(repository, never()).marcarEstornado(anyLong(), anyLong(), any());
    }

    @Test
    void lancamentoJaEstornadoERecusadoSemGravar() {
        when(repository.buscarPorIdNoDia(4823L, 17L))
                .thenReturn(Optional.of(venda(OffsetDateTime.parse("2026-12-01T12:00:00-03:00"))));

        var erro = assertThrows(BusinessException.class, () -> service.estornar("17", "4823"));

        assertEquals(MensagensLancamento.MOVIMENTACAO_JA_ESTORNADA, erro.getMessage());
        verify(repository, never()).marcarEstornado(anyLong(), anyLong(), any());
    }

    @Test
    void gravacaoSemLinhaAlteradaETratadaComoJaEstornada() {
        when(repository.buscarPorIdNoDia(4823L, 17L)).thenReturn(Optional.of(venda(null)));
        when(repository.marcarEstornado(4823L, 17L, INSTANTE)).thenReturn(0);

        var erro = assertThrows(BusinessException.class, () -> service.estornar("17", "4823"));

        assertEquals(MensagensLancamento.MOVIMENTACAO_JA_ESTORNADA, erro.getMessage());
    }

    @Test
    void naoUsaAGuardaComOTextoCruDoCaminho() {
        when(repository.buscarPorIdNoDia(4823L, 17L)).thenReturn(Optional.of(venda(null)));
        when(repository.marcarEstornado(4823L, 17L, INSTANTE)).thenReturn(1);

        service.estornar("0017", "4823");

        verify(guard).validar("17");
        verify(guard, never()).validar("0017");
    }
}
