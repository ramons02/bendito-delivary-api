package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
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
class DiaFusoTest {

    @Mock IDiaRepository repository;
    @Mock IDiaValidation validation;
    @Mock IResumoDiaRepository resumoRepository;

    @Test
    void oNovoDiaUsaADataEHoraDoFusoDoRestaurante() {
        ZoneId fuso = ZoneId.of("America/Sao_Paulo");
        // 02:30 UTC do dia 3 ainda é 23:30 do dia 2 em São Paulo.
        Clock relogio = Clock.fixed(Instant.parse("2026-12-03T02:30:00Z"), fuso);

        DiaModel emAndamento = new DiaModel();
        emAndamento.setId(10L);
        emAndamento.setDataInicio(LocalDate.of(2026, 12, 2));
        emAndamento.setHoraInicio(LocalTime.of(8, 0));
        emAndamento.setEstado(EstadoDia.EM_ANDAMENTO);
        emAndamento.setAtivo(true);

        when(validation.interpretarDiaId("10")).thenReturn(10L);
        when(repository.buscarPorId(10L)).thenReturn(Optional.of(emAndamento));
        when(repository.buscarEmAndamentoParaAtualizacao()).thenReturn(Optional.of(emAndamento));
        when(repository.existeLancamento(10L)).thenReturn(true);
        when(repository.inserirNovoDia(any(DiaModel.class))).thenAnswer(inv -> {
            DiaModel novo = inv.getArgument(0);
            novo.setId(11L);
            return novo;
        });
        when(repository.resumo(10L)).thenReturn(vazio());
        when(repository.resumo(11L)).thenReturn(vazio());

        when(resumoRepository.somarTotais(10L)).thenReturn(FechamentoTesteApoio.totaisZerados());

        DiaService service = new DiaService(repository, new DiaMapper(), validation, new FechamentoValidation(),
                resumoRepository, relogio);

        EncerramentoDiaDTO resposta = service.encerrarDia(FechamentoTesteApoio.entrada("10"));

        assertEquals("2026-12-02", resposta.diaEmAndamento().getDataInicio());
        assertEquals("23:30:00", resposta.diaEmAndamento().getHoraInicio());
        assertEquals("2026-12-02T23:30:00-03:00", resposta.diaEncerrado().getEncerradoEm());
    }

    private DiaResumo vazio() {
        return new DiaResumo(0L, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
