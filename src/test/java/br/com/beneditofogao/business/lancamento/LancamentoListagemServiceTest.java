package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.business.dia.DiaLancamentoGuard;
import br.com.beneditofogao.business.dia.DiaModel;
import br.com.beneditofogao.business.dia.EstadoDia;
import br.com.beneditofogao.business.dia.IDiaRepository;
import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LancamentoListagemServiceTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-01T15:35:09Z"), FUSO);

    private ILancamentoRepository repository;
    private IDiaRepository diaRepository;
    private DiaLancamentoGuard guard;
    private LancamentoService service;

    @BeforeEach
    void preparar() {
        repository = mock(ILancamentoRepository.class);
        diaRepository = mock(IDiaRepository.class);
        guard = mock(DiaLancamentoGuard.class);
        service = new LancamentoService(repository, new LancamentoMapper(), new LancamentoValidation(),
                guard, RELOGIO, diaRepository);
    }

    private static DiaModel dia(Long id, EstadoDia estado) {
        DiaModel dia = new DiaModel();
        dia.setId(id);
        dia.setEstado(estado);
        return dia;
    }

    private static LancamentoModel lancamento(Long id, String registradoEm, String estornadoEm) {
        LancamentoModel m = new LancamentoModel();
        m.setId(id);
        m.setDiaId(17L);
        m.setTipo(LancamentoTipo.VENDA);
        m.setValor(new BigDecimal("40.00"));
        m.setCanal(CanalVenda.IFOOD);
        m.setFormaPagamento(FormaPagamento.PIX);
        m.setOrigem(OrigemLancamento.MANUAL);
        m.setAtivo(true);
        m.setRegistradoEm(OffsetDateTime.parse(registradoEm));
        m.setEstornadoEm(estornadoEm == null ? null : OffsetDateTime.parse(estornadoEm));
        return m;
    }

    @Test
    void devolveOEstadoDoDiaEOsItensNaOrdemRecebida() {
        when(diaRepository.buscarPorId(17L)).thenReturn(Optional.of(dia(17L, EstadoDia.EM_ANDAMENTO)));
        when(repository.listarPorDia(17L)).thenReturn(List.of(
                lancamento(4824L, "2026-12-01T12:10:44-03:00", null),
                lancamento(4823L, "2026-12-01T11:40:02-03:00", "2026-12-01T12:41:17-03:00"),
                lancamento(4822L, "2026-12-01T11:02:09-03:00", null)));

        MovimentacoesDiaDTO resposta = service.listar("17");

        assertEquals(17L, resposta.getDiaId());
        assertEquals("EM_ANDAMENTO", resposta.getEstado());
        assertEquals(List.of(4824L, 4823L, 4822L),
                resposta.getItens().stream().map(LancamentoDTO::getId).toList());
        LancamentoDTO estornada = resposta.getItens().get(1);
        assertTrue(estornada.isEstornado());
        assertEquals("2026-12-01T12:41:17-03:00", estornada.getEstornadoEm());
        LancamentoDTO valida = resposta.getItens().get(0);
        assertFalse(valida.isEstornado());
        assertNull(valida.getEstornadoEm());
    }

    @Test
    void respondeODiaEncerradoNormalmente() {
        when(diaRepository.buscarPorId(16L)).thenReturn(Optional.of(dia(16L, EstadoDia.ENCERRADO)));
        when(repository.listarPorDia(16L)).thenReturn(List.of(lancamento(1L, "2026-11-30T10:00:00-03:00", null)));

        MovimentacoesDiaDTO resposta = service.listar("16");

        assertEquals("ENCERRADO", resposta.getEstado());
        assertEquals(1, resposta.getItens().size());
        verifyNoInteractions(guard);
    }

    @Test
    void devolveListaVaziaQuandoODiaNaoTemMovimentacoes() {
        when(diaRepository.buscarPorId(17L)).thenReturn(Optional.of(dia(17L, EstadoDia.EM_ANDAMENTO)));
        when(repository.listarPorDia(17L)).thenReturn(List.of());

        assertTrue(service.listar("17").getItens().isEmpty());
    }

    @Test
    void aceitaZerosAEsquerda() {
        when(diaRepository.buscarPorId(17L)).thenReturn(Optional.of(dia(17L, EstadoDia.EM_ANDAMENTO)));
        when(repository.listarPorDia(17L)).thenReturn(List.of());

        assertEquals(17L, service.listar("017").getDiaId());
    }

    @Test
    void diaInexistenteViraDiaNaoEncontradoSemListar() {
        when(diaRepository.buscarPorId(999999L)).thenReturn(Optional.empty());

        EntidadeNaoEncontradaException erro =
                assertThrows(EntidadeNaoEncontradaException.class, () -> service.listar("999999"));

        assertEquals("Dia não encontrado.", erro.getMessage());
        verify(repository, never()).listarPorDia(anyLong());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "atual", "", "+17", "-1", " 17", "17 ", "١٧", "99999999999999999999"})
    void formatoInvalidoViraDiaNaoEncontradoSemLerNada(String diaId) {
        EntidadeNaoEncontradaException erro =
                assertThrows(EntidadeNaoEncontradaException.class, () -> service.listar(diaId));

        assertEquals("Dia não encontrado.", erro.getMessage());
        verifyNoInteractions(diaRepository);
        verify(repository, never()).listarPorDia(anyLong());
    }
}
