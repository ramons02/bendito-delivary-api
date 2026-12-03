package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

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

@ExtendWith(MockitoExtension.class)
class DiaServiceDiaAnteriorTest {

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
    }

    @Test
    void marcaComoDataAnteriorQuandoODiaComecouOntem() {
        DiaModel ontem = dia(1L, LocalDate.of(2026, 12, 1));
        when(repository.buscarEmAndamento()).thenReturn(Optional.of(ontem));
        when(repository.resumo(1L)).thenReturn(DiaResumo.vazio());

        DiaDTO dto = service.buscarAtual();

        assertTrue(dto.isIniciadoEmDataAnterior());
        assertTrue(dto.getDataInicio().equals("2026-12-01"));
    }

    @Test
    void naoMarcaQuandoODiaComecouHoje() {
        DiaModel hoje = dia(2L, LocalDate.of(2026, 12, 2));
        when(repository.buscarEmAndamento()).thenReturn(Optional.of(hoje));
        when(repository.resumo(2L)).thenReturn(DiaResumo.vazio());

        DiaDTO dto = service.buscarAtual();

        assertFalse(dto.isIniciadoEmDataAnterior());
    }

    private DiaModel dia(Long id, LocalDate dataInicio) {
        DiaModel dia = new DiaModel();
        dia.setId(id);
        dia.setDataInicio(dataInicio);
        dia.setHoraInicio(LocalTime.of(8, 0));
        dia.setEstado(EstadoDia.EM_ANDAMENTO);
        dia.setAtivo(true);
        return dia;
    }
}
