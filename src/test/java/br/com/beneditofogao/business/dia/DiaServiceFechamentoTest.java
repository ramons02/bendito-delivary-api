package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.core.exceptions.BusinessException;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DiaServiceFechamentoTest {

    private static final Clock RELOGIO =
            Clock.fixed(Instant.parse("2026-12-02T23:00:00Z"), ZoneId.of("America/Sao_Paulo"));

    @Mock IDiaRepository repository;
    @Mock IResumoDiaRepository resumoRepository;

    DiaService service;

    @BeforeEach
    void preparar() {
        service = new DiaService(repository, new DiaMapper(), new DiaValidation(), new FechamentoValidation(),
                resumoRepository, RELOGIO);
    }

    private static DiaModel dia(Long id, EstadoDia estado) {
        DiaModel dia = new DiaModel();
        dia.setId(id);
        dia.setDataInicio(LocalDate.of(2026, 12, 2));
        dia.setHoraInicio(LocalTime.of(8, 0));
        dia.setEstado(estado);
        dia.setAtivo(true);
        return dia;
    }

    /** Dinheiro em gaveta de 55.00: vendas em dinheiro de 100.00 menos saídas da gaveta de 45.00. */
    private static ResumoDiaTotais gaveta55() {
        return new ResumoDiaTotais(new BigDecimal("100.00"), Map.of(), new BigDecimal("130.00"),
                new BigDecimal("45.00"), BigDecimal.ZERO, new BigDecimal("45.00"));
    }

    private void diaEmAndamentoComGaveta55() {
        DiaModel dia = dia(17L, EstadoDia.EM_ANDAMENTO);
        when(repository.buscarPorId(17L)).thenReturn(Optional.of(dia));
        when(repository.existeLancamento(17L)).thenReturn(true);
        when(resumoRepository.somarTotais(17L)).thenReturn(gaveta55());
    }

    @Test
    void conferirCalculaEsperadoDiferencaESituacaoSemGravar() {
        diaEmAndamentoComGaveta55();

        ConferenciaDTO conferencia = service.conferirCaixa(new FechamentoEntradaDTO("17", "80.00", "20.00", null));

        assertEquals(new ConferenciaDTO(17L, "20.00", "75.00", "80.00", "5.00", "SOBRA"), conferencia);
        verify(repository, never()).encerrar(any());
        verify(repository, never()).inserirNovoDia(any());
        verify(repository, never()).buscarEmAndamentoParaAtualizacao();
    }

    @Test
    void conferirComFaltaEExato() {
        diaEmAndamentoComGaveta55();
        assertEquals("FALTA", service.conferirCaixa(new FechamentoEntradaDTO("17", "70", "20", null)).situacao());
        assertEquals("-5.00", service.conferirCaixa(new FechamentoEntradaDTO("17", "70", "20", null)).diferenca());
        assertEquals("EXATO", service.conferirCaixa(new FechamentoEntradaDTO("17", "75", "20", null)).situacao());
    }

    @Test
    void conferirSemDiaIdRespondeCampoObrigatorioAntesDosValores() {
        var ex = assertThrows(FieldValidationException.class,
                () -> service.conferirCaixa(new FechamentoEntradaDTO(null, "abc", null, null)));
        assertEquals("diaId", ex.getField());
        verifyNoInteractions(repository, resumoRepository);
    }

    @Test
    void campoInvalidoComDiaInexistenteRespondeOCampoSemAcessarORepositorio() {
        var ex = assertThrows(FieldValidationException.class,
                () -> service.conferirCaixa(new FechamentoEntradaDTO("999", "abc", null, null)));
        assertEquals("valorContado", ex.getField());
        var exEncerrar = assertThrows(FieldValidationException.class,
                () -> service.encerrarDia(new FechamentoEntradaDTO("abc", "10", null, null)));
        assertEquals("valorEsperado", exEncerrar.getField());
        verifyNoInteractions(repository, resumoRepository);
    }

    @Test
    void conferirDiaInexistenteENaoNumerico() {
        when(repository.buscarPorId(999L)).thenReturn(Optional.empty());
        assertThrows(DiaNaoEncontradoException.class,
                () -> service.conferirCaixa(new FechamentoEntradaDTO("999", "10", null, null)));
        assertThrows(DiaNaoEncontradoException.class,
                () -> service.conferirCaixa(new FechamentoEntradaDTO("abc", "10", null, null)));
    }

    @Test
    void conferirDiaEncerradoRespondeJaEncerradoSemLeituraTravada() {
        when(repository.buscarPorId(17L)).thenReturn(Optional.of(dia(17L, EstadoDia.ENCERRADO)));
        var ex = assertThrows(BusinessException.class,
                () -> service.conferirCaixa(new FechamentoEntradaDTO("17", "10", null, null)));
        assertEquals(DiaMensagens.DIA_JA_ENCERRADO, ex.getMessage());
        verify(repository, never()).buscarEmAndamentoParaAtualizacao();
    }

    @Test
    void conferirDiaSemMovimentacoes() {
        when(repository.buscarPorId(17L)).thenReturn(Optional.of(dia(17L, EstadoDia.EM_ANDAMENTO)));
        when(repository.existeLancamento(17L)).thenReturn(false);
        var ex = assertThrows(BusinessException.class,
                () -> service.conferirCaixa(new FechamentoEntradaDTO("17", "10", null, null)));
        assertEquals(DiaMensagens.DIA_SEM_MOVIMENTACOES, ex.getMessage());
        verifyNoInteractions(resumoRepository);
    }

    @Test
    void encerrarGravaOsQuatroValoresECriaONovoDia() {
        diaEmAndamentoComGaveta55();
        DiaModel emAndamento = dia(17L, EstadoDia.EM_ANDAMENTO);
        when(repository.buscarEmAndamentoParaAtualizacao()).thenReturn(Optional.of(emAndamento));
        when(repository.inserirNovoDia(any())).thenAnswer(inv -> {
            DiaModel novo = inv.getArgument(0);
            novo.setId(18L);
            return novo;
        });
        when(repository.resumo(any())).thenReturn(DiaResumo.vazio());

        EncerramentoDiaDTO resposta = service.encerrarDia(new FechamentoEntradaDTO("17", "80", "20", "75"));

        ArgumentCaptor<DiaModel> encerrado = ArgumentCaptor.forClass(DiaModel.class);
        verify(repository).encerrar(encerrado.capture());
        assertEquals(new BigDecimal("20.00"), encerrado.getValue().getTrocoInicial());
        assertEquals(new BigDecimal("75.00"), encerrado.getValue().getValorEsperado());
        assertEquals(new BigDecimal("80.00"), encerrado.getValue().getValorContado());
        assertEquals(new BigDecimal("5.00"), encerrado.getValue().getDiferenca());
        assertEquals("SOBRA", resposta.diaEncerrado().getSituacao());
        assertEquals("5.00", resposta.diaEncerrado().getDiferenca());
        assertEquals(null, resposta.diaEmAndamento().getValorContado());
    }

    @Test
    void encerrarComEsperadoDeEscalaDiferenteEAceito() {
        diaEmAndamentoComGaveta55();
        when(repository.buscarEmAndamentoParaAtualizacao()).thenReturn(Optional.of(dia(17L, EstadoDia.EM_ANDAMENTO)));
        when(repository.inserirNovoDia(any())).thenAnswer(inv -> inv.getArgument(0));
        when(repository.resumo(any())).thenReturn(DiaResumo.vazio());

        service.encerrarDia(new FechamentoEntradaDTO("17", "75", "20", "75.0"));

        verify(repository).encerrar(any());
    }

    @Test
    void encerrarComConferenciaDesatualizadaNaoGravaNemCriaDia() {
        diaEmAndamentoComGaveta55();
        when(repository.buscarEmAndamentoParaAtualizacao()).thenReturn(Optional.of(dia(17L, EstadoDia.EM_ANDAMENTO)));

        var ex = assertThrows(BusinessException.class,
                () -> service.encerrarDia(new FechamentoEntradaDTO("17", "80", "20", "70.00")));

        assertEquals(FechamentoMensagens.CONFERENCIA_DESATUALIZADA, ex.getMessage());
        verify(repository, never()).encerrar(any());
        verify(repository, never()).inserirNovoDia(any());
    }

    @Test
    void encerrarDiaSemMovimentacoesRecusaAntesDaConferencia() {
        DiaModel dia = dia(17L, EstadoDia.EM_ANDAMENTO);
        when(repository.buscarPorId(17L)).thenReturn(Optional.of(dia));
        when(repository.buscarEmAndamentoParaAtualizacao()).thenReturn(Optional.of(dia));
        when(repository.existeLancamento(17L)).thenReturn(false);

        var ex = assertThrows(BusinessException.class,
                () -> service.encerrarDia(new FechamentoEntradaDTO("17", "0", null, "999")));

        assertEquals(DiaMensagens.DIA_SEM_MOVIMENTACOES, ex.getMessage());
        verifyNoInteractions(resumoRepository);
        verify(repository, never()).encerrar(any());
    }
}
