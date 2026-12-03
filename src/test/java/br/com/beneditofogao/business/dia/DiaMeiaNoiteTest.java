package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DiaMeiaNoiteTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    @Mock IDiaRepository repository;
    @Mock IDiaValidation validation;

    @Test
    void naoRecriaODiaEmAndamentoDepoisDaMeiaNoite() {
        DiaModel diaDeOntem = new DiaModel();
        diaDeOntem.setId(5L);
        diaDeOntem.setDataInicio(LocalDate.of(2026, 12, 2));
        diaDeOntem.setHoraInicio(LocalTime.of(23, 50));
        diaDeOntem.setEstado(EstadoDia.EM_ANDAMENTO);
        diaDeOntem.setAtivo(true);

        when(repository.buscarEmAndamento()).thenReturn(Optional.of(diaDeOntem));
        when(repository.resumo(5L)).thenReturn(new DiaResumo(
                2L, new java.math.BigDecimal("20.00"), java.math.BigDecimal.ZERO,
                java.math.BigDecimal.ZERO, new java.math.BigDecimal("20.00")));

        // 03:05 UTC de 3 de dezembro equivale a 00:05 em São Paulo.
        Clock depoisDaMeiaNoite =
                Clock.fixed(Instant.parse("2026-12-03T03:05:00Z"), FUSO);
        DiaService service = new DiaService(repository, new DiaMapper(), validation, new FechamentoValidation(),
                null, depoisDaMeiaNoite);

        DiaDTO dto = service.buscarAtual();

        assertEquals(5L, dto.getId());
        assertEquals("2026-12-02", dto.getDataInicio());
        assertEquals("23:50:00", dto.getHoraInicio());
        assertEquals(2L, dto.getTotalLancamentos());
        assertTrue(dto.isIniciadoEmDataAnterior());
        verify(repository, never()).salvar(any());
    }
}
