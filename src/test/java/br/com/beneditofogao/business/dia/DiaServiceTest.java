package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.core.exceptions.BusinessException;
import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
import br.com.beneditofogao.core.exceptions.NegocioException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class DiaServiceTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Clock RELOGIO =
            Clock.fixed(Instant.parse("2026-12-02T11:30:00Z"), FUSO);

    @Mock IDiaRepository repository;
    @Mock IDiaValidation validation;
    @Mock IResumoDiaRepository resumoRepository;

    DiaService service;

    @BeforeEach
    void preparar() {
        service = new DiaService(repository, new DiaMapper(), validation, new FechamentoValidation(),
                resumoRepository, RELOGIO);
        // Esperado zero, igual ao do corpo de FechamentoTesteApoio.entrada (HU-008).
        lenient().when(resumoRepository.somarTotais(any())).thenReturn(FechamentoTesteApoio.totaisZerados());
    }

    @Test
    void primeiroAcessoCriaODiaComDataEHoraDoRelogio() {
        when(repository.buscarEmAndamento()).thenReturn(Optional.empty());
        when(repository.salvar(any(DiaModel.class))).thenAnswer(inv -> {
            DiaModel dia = inv.getArgument(0);
            dia.setId(1L);
            return dia;
        });
        when(repository.resumo(1L)).thenReturn(semLancamentos());

        DiaDTO dto = service.buscarAtual();

        assertEquals(1L, dto.getId());
        assertEquals("2026-12-02", dto.getDataInicio());
        assertEquals("08:30:00", dto.getHoraInicio());
        assertEquals("EM_ANDAMENTO", dto.getEstado());
        assertEquals(0L, dto.getTotalLancamentos());
        assertFalse(dto.isIniciadoEmDataAnterior());
        verify(validation).validar(any(DiaModel.class));
        verify(repository).salvar(any(DiaModel.class));
    }

    @Test
    void chamadasSeguintesDevolvemOMesmoDiaSemCriarOutro() {
        DiaModel existente = dia(7L, LocalDate.of(2026, 12, 2), LocalTime.of(8, 15));
        when(repository.buscarEmAndamento()).thenReturn(Optional.of(existente));
        when(repository.resumo(7L)).thenReturn(semLancamentos());

        DiaDTO dto = service.buscarAtual();

        assertEquals(7L, dto.getId());
        assertEquals("2026-12-02", dto.getDataInicio());
        assertEquals("08:15:00", dto.getHoraInicio());
        verify(repository, never()).salvar(any());
    }

    @Test
    void contaOsLancamentosEDevolveOsTotaisDoDia() {
        DiaModel existente = dia(7L, LocalDate.of(2026, 12, 2), LocalTime.of(8, 15));
        when(repository.buscarEmAndamento()).thenReturn(Optional.of(existente));
        when(repository.resumo(7L)).thenReturn(new DiaResumo(
                5L, new BigDecimal("250.00"), new BigDecimal("50.00"),
                new BigDecimal("15.00"), new BigDecimal("200.00")));

        DiaDTO dto = service.buscarAtual();

        assertEquals(5L, dto.getTotalLancamentos());
        assertEquals("250.00", dto.getTotalEntradas());
        assertEquals("50.00", dto.getTotalDespesas());
        assertEquals("15.00", dto.getTotalSangrias());
        assertEquals("200.00", dto.getResultado());
    }

    @Test
    void conflitoDeUnicidadeDevolveODiaJaCriado() {
        DiaModel existente = dia(9L, LocalDate.of(2026, 12, 2), LocalTime.of(8, 20));
        when(repository.buscarEmAndamento()).thenReturn(Optional.empty(), Optional.of(existente));
        when(repository.salvar(any(DiaModel.class)))
                .thenThrow(new DataIntegrityViolationException("unique_dia_em_andamento"));
        when(repository.resumo(9L)).thenReturn(semLancamentos());

        DiaDTO dto = service.buscarAtual();

        assertEquals(9L, dto.getId());
        assertEquals("08:20:00", dto.getHoraInicio());
    }

    @Test
    void naoSalvaQuandoAValidacaoFalha() {
        when(repository.buscarEmAndamento()).thenReturn(Optional.empty());
        doThrow(new NegocioException("Data de início é obrigatório"))
                .when(validation).validar(any(DiaModel.class));

        assertThrows(NegocioException.class, () -> service.buscarAtual());
        verify(repository, never()).salvar(any());
    }

    @Test
    void encerrarDiaEncerraECriaODiaSeguinteNaMesmaOperacao() {
        DiaModel emAndamento = dia(17L, LocalDate.of(2026, 12, 2), LocalTime.of(8, 15));
        when(validation.interpretarDiaId("17")).thenReturn(17L);
        when(repository.buscarPorId(17L)).thenReturn(Optional.of(emAndamento));
        when(repository.buscarEmAndamentoParaAtualizacao()).thenReturn(Optional.of(emAndamento));
        when(repository.existeLancamento(17L)).thenReturn(true);
        when(repository.inserirNovoDia(any(DiaModel.class))).thenAnswer(inv -> {
            DiaModel novo = inv.getArgument(0);
            novo.setId(18L);
            return novo;
        });
        when(repository.resumo(17L)).thenReturn(new DiaResumo(
                1L, new BigDecimal("10.00"), BigDecimal.ZERO,
                BigDecimal.ZERO, new BigDecimal("10.00")));
        when(repository.resumo(18L)).thenReturn(semLancamentos());

        EncerramentoDiaDTO resposta = service.encerrarDia(FechamentoTesteApoio.entrada("17"));

        assertNotNull(resposta);
        assertEquals(17L, resposta.diaEncerrado().getId());
        assertEquals("ENCERRADO", resposta.diaEncerrado().getEstado());
        assertEquals("2026-12-02T08:30:00-03:00", resposta.diaEncerrado().getEncerradoEm());
        assertEquals(18L, resposta.diaEmAndamento().getId());
        assertEquals("2026-12-02", resposta.diaEmAndamento().getDataInicio());
        assertEquals("08:30:00", resposta.diaEmAndamento().getHoraInicio());
        assertEquals("EM_ANDAMENTO", resposta.diaEmAndamento().getEstado());
        assertEquals(0L, resposta.diaEmAndamento().getTotalLancamentos());

        ArgumentCaptor<DiaModel> encerrado = ArgumentCaptor.forClass(DiaModel.class);
        verify(repository).encerrar(encerrado.capture());
        assertEquals(EstadoDia.ENCERRADO, encerrado.getValue().getEstado());
        assertEquals(OffsetDateTime.parse("2026-12-02T08:30:00-03:00"),
                encerrado.getValue().getEncerradoEm());

        ArgumentCaptor<DiaModel> novo = ArgumentCaptor.forClass(DiaModel.class);
        verify(repository).inserirNovoDia(novo.capture());
        assertEquals(EstadoDia.EM_ANDAMENTO, novo.getValue().getEstado());
        assertEquals(LocalDate.of(2026, 12, 2), novo.getValue().getDataInicio());
        assertEquals(LocalTime.of(8, 30), novo.getValue().getHoraInicio());
        verify(validation).validar(novo.getValue());
    }

    @Test
    void encerrarDiaRecusaIdQueNaoEODiaEmAndamento() {
        DiaModel antigo = dia(17L, LocalDate.of(2026, 12, 2), LocalTime.of(8, 15));
        DiaModel novo = dia(18L, LocalDate.of(2026, 12, 2), LocalTime.of(9, 0));
        when(validation.interpretarDiaId("17")).thenReturn(17L);
        when(repository.buscarPorId(17L)).thenReturn(Optional.of(antigo));
        when(repository.buscarEmAndamentoParaAtualizacao()).thenReturn(Optional.of(novo));
        doThrow(new BusinessException(DiaMensagens.DIA_JA_ENCERRADO))
                .when(validation).validarEncerramento(antigo, novo);

        var ex = assertThrows(BusinessException.class, () -> service.encerrarDia(FechamentoTesteApoio.entrada("17")));

        assertEquals(DiaMensagens.DIA_JA_ENCERRADO, ex.getMessage());
        verify(repository, never()).encerrar(any());
        verify(repository, never()).inserirNovoDia(any());
    }

    @Test
    void encerrarDiaRecusaDiaSemMovimentacoes() {
        DiaModel emAndamento = dia(17L, LocalDate.of(2026, 12, 2), LocalTime.of(8, 15));
        when(validation.interpretarDiaId("17")).thenReturn(17L);
        when(repository.buscarPorId(17L)).thenReturn(Optional.of(emAndamento));
        when(repository.buscarEmAndamentoParaAtualizacao()).thenReturn(Optional.of(emAndamento));
        when(repository.existeLancamento(17L)).thenReturn(false);
        doThrow(new BusinessException(DiaMensagens.DIA_SEM_MOVIMENTACOES))
                .when(validation).validarTemMovimentacoes(false);

        var ex = assertThrows(BusinessException.class, () -> service.encerrarDia(FechamentoTesteApoio.entrada("17")));

        assertEquals(DiaMensagens.DIA_SEM_MOVIMENTACOES, ex.getMessage());
        verify(repository, never()).encerrar(any());
        verify(repository, never()).inserirNovoDia(any());
    }

    @Test
    void encerrarDiaSemDiaEmAndamentoRespondeNaoEncontrado() {
        DiaModel diaExistente = dia(17L, LocalDate.of(2026, 12, 2), LocalTime.of(8, 15));
        when(validation.interpretarDiaId("17")).thenReturn(17L);
        when(repository.buscarPorId(17L)).thenReturn(Optional.of(diaExistente));
        when(repository.buscarEmAndamentoParaAtualizacao()).thenReturn(Optional.empty());

        var ex = assertThrows(EntidadeNaoEncontradaException.class,
                () -> service.encerrarDia(FechamentoTesteApoio.entrada("17")));

        assertEquals(DiaMensagens.SEM_DIA_EM_ANDAMENTO, ex.getMessage());
        verify(repository, never()).encerrar(any());
    }

    @Test
    void encerrarDiaQuandoOutraRequisicaoJaCriouODiaNovoRespondeJaEncerrado() {
        DiaModel diaExistente = dia(17L, LocalDate.of(2026, 12, 2), LocalTime.of(8, 15));
        DiaModel novo = dia(18L, LocalDate.of(2026, 12, 2), LocalTime.of(9, 0));
        when(validation.interpretarDiaId("17")).thenReturn(17L);
        when(repository.buscarPorId(17L)).thenReturn(Optional.of(diaExistente));
        when(repository.buscarEmAndamentoParaAtualizacao()).thenReturn(Optional.empty());
        when(repository.buscarEmAndamento()).thenReturn(Optional.of(novo));

        var ex = assertThrows(BusinessException.class, () -> service.encerrarDia(FechamentoTesteApoio.entrada("17")));

        assertEquals(DiaMensagens.DIA_JA_ENCERRADO, ex.getMessage());
        verify(repository, never()).encerrar(any());
        verify(repository, never()).inserirNovoDia(any());
    }

    @Test
    void encerrarDiaInexistenteRespondeDiaNaoEncontrado() {
        when(validation.interpretarDiaId("999")).thenReturn(999L);
        when(repository.buscarPorId(999L)).thenReturn(Optional.empty());

        var ex = assertThrows(EntidadeNaoEncontradaException.class,
                () -> service.encerrarDia(FechamentoTesteApoio.entrada("999")));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, ex.getMessage());
        verify(repository, never()).buscarEmAndamentoParaAtualizacao();
    }

    @Test
    void encerrarDiaComIdEmBrancoRespondeCampoObrigatorio() {
        // Desde a HU-008 a presença do diaId é conferida pelo serviço, antes dos valores.
        var ex = assertThrows(FieldValidationException.class, () -> service.encerrarDia(FechamentoTesteApoio.entrada(" ")));

        assertEquals(DiaMensagens.DIA_ID_OBRIGATORIO, ex.getMessage());
        verify(repository, never()).buscarPorId(any());
    }

    @Test
    void listarEncerradosMapeiaOsValoresDoFechamento() {
        DiaModel encerrado = dia(17L, LocalDate.of(2026, 12, 2), LocalTime.of(8, 15));
        encerrado.setEstado(EstadoDia.ENCERRADO);
        encerrado.setEncerradoEm(OffsetDateTime.parse("2026-12-02T23:48:12-03:00"));
        DiaResumo resumo = new DiaResumo(12L, new BigDecimal("842.50"),
                new BigDecimal("120.00"), new BigDecimal("50.00"),
                new BigDecimal("722.50"));
        when(repository.listarEncerradosComResumo())
                .thenReturn(List.of(new IDiaRepository.DiaComResumo(encerrado, resumo)));

        List<DiaDTO> itens = service.listarEncerrados();

        assertEquals(1, itens.size());
        DiaDTO item = itens.get(0);
        assertEquals(17L, item.getId());
        assertEquals("2026-12-02", item.getDataInicio());
        assertEquals("08:15:00", item.getHoraInicio());
        assertEquals("ENCERRADO", item.getEstado());
        assertEquals("2026-12-02T23:48:12-03:00", item.getEncerradoEm());
        assertEquals(12L, item.getTotalLancamentos());
        assertEquals("842.50", item.getTotalEntradas());
        assertEquals("120.00", item.getTotalDespesas());
        assertEquals("50.00", item.getTotalSangrias());
        assertEquals("722.50", item.getResultado());
    }

    private DiaModel dia(Long id, LocalDate dataInicio, LocalTime horaInicio) {
        DiaModel dia = new DiaModel();
        dia.setId(id);
        dia.setDataInicio(dataInicio);
        dia.setHoraInicio(horaInicio);
        dia.setEstado(EstadoDia.EM_ANDAMENTO);
        dia.setAtivo(true);
        return dia;
    }

    private DiaResumo semLancamentos() {
        return new DiaResumo(0L, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
