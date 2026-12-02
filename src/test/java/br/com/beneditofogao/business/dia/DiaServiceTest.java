package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.core.exceptions.NegocioException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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

    DiaService service;

    @BeforeEach
    void preparar() {
        service = new DiaService(repository, new DiaMapper(), validation, RELOGIO);
    }

    @Test
    void primeiroAcessoCriaODiaComDataEHoraDoRelogio() {
        when(repository.buscarEmAndamento()).thenReturn(Optional.empty());
        when(repository.salvar(any(DiaModel.class))).thenAnswer(inv -> {
            DiaModel dia = inv.getArgument(0);
            dia.setId(1L);
            return dia;
        });
        when(repository.contarLancamentos(1L)).thenReturn(0L);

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
        when(repository.contarLancamentos(7L)).thenReturn(0L);

        DiaDTO dto = service.buscarAtual();

        assertEquals(7L, dto.getId());
        assertEquals("2026-12-02", dto.getDataInicio());
        assertEquals("08:15:00", dto.getHoraInicio());
        verify(repository, never()).salvar(any());
    }

    @Test
    void contaOsLancamentosDoDia() {
        DiaModel existente = dia(7L, LocalDate.of(2026, 12, 2), LocalTime.of(8, 15));
        when(repository.buscarEmAndamento()).thenReturn(Optional.of(existente));
        when(repository.contarLancamentos(7L)).thenReturn(5L);

        DiaDTO dto = service.buscarAtual();

        assertEquals(5L, dto.getTotalLancamentos());
    }

    @Test
    void conflitoDeUnicidadeDevolveODiaJaCriado() {
        DiaModel existente = dia(9L, LocalDate.of(2026, 12, 2), LocalTime.of(8, 20));
        when(repository.buscarEmAndamento()).thenReturn(Optional.empty(), Optional.of(existente));
        when(repository.salvar(any(DiaModel.class)))
                .thenThrow(new DataIntegrityViolationException("unique_dia_em_andamento"));
        when(repository.contarLancamentos(9L)).thenReturn(0L);

        DiaDTO dto = service.buscarAtual();

        assertEquals(9L, dto.getId());
        assertEquals("08:20:00", dto.getHoraInicio());
    }

    @Test
    void naoSalvaQuandoAValidacaoFalha() {
        when(repository.buscarEmAndamento()).thenReturn(Optional.empty());
        doThrow(new NegocioException("Data de início é obrigatório")).when(validation).validar(any(DiaModel.class));

        assertThrows(NegocioException.class, () -> service.buscarAtual());
        verify(repository, never()).salvar(any());
    }

    @Test
    void diaComecadoHojeNaoEMarcadoComoDataAnterior() {
        DiaModel hoje = dia(3L, LocalDate.of(2026, 12, 2), LocalTime.of(10, 0));
        when(repository.buscarEmAndamento()).thenReturn(Optional.of(hoje));
        when(repository.contarLancamentos(3L)).thenReturn(1L);

        DiaDTO dto = service.buscarAtual();

        assertFalse(dto.isIniciadoEmDataAnterior());
        assertTrue(dto.getDataInicio().equals("2026-12-02"));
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
}
