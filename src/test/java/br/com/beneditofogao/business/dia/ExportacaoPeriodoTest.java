package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.business.lancamento.ILancamentoRepository;
import br.com.beneditofogao.business.pedido.IItensVendidosService;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Período da exportação da lista (HU-011) pelo {@code HistoricoValidation} real da
 * HU-009: mesmas datas aceitas e mesmas recusas do filtro do histórico.
 */
@ExtendWith(MockitoExtension.class)
class ExportacaoPeriodoTest {

    @Mock IDiaRepository diaRepository;
    @Mock IResumoDiaRepository resumoRepository;
    @Mock IDetalheDiaRepository detalheRepository;
    @Mock ILancamentoRepository lancamentoRepository;
    @Mock IItensVendidosService itensVendidosService;

    ExportacaoDiaService service;

    @BeforeEach
    void preparar() {
        service = new ExportacaoDiaService(diaRepository, new HistoricoValidation(), resumoRepository,
                detalheRepository, lancamentoRepository, itensVendidosService,
                new ExportacaoCsvMapper(Clock.system(ZoneId.of("America/Sao_Paulo"))));
    }

    private void aceita(String dataInicial, String dataFinal, PeriodoFiltro esperado) {
        when(diaRepository.listarEncerradosComResumo(any())).thenReturn(List.of());
        service.exportarLista(dataInicial, dataFinal);
        verify(diaRepository).listarEncerradosComResumo(esperado);
    }

    @Test
    void semDatasExportaTodoOHistorico() {
        aceita(null, null, PeriodoFiltro.semFiltro());
    }

    @Test
    void datasVaziasValemComoNaoInformadas() {
        aceita("", "", PeriodoFiltro.semFiltro());
    }

    @Test
    void soADataInicial() {
        aceita("2026-03-01", null, new PeriodoFiltro(LocalDate.of(2026, 3, 1), null));
    }

    @Test
    void soADataFinal() {
        aceita(null, "2026-03-31", new PeriodoFiltro(null, LocalDate.of(2026, 3, 31)));
    }

    @Test
    void asDuasIguais() {
        LocalDate dia = LocalDate.of(2026, 3, 11);
        aceita("2026-03-11", "2026-03-11", new PeriodoFiltro(dia, dia));
    }

    @Test
    void inicialPosteriorAFinalEAceita() {
        aceita("2026-03-20", "2026-03-10",
                new PeriodoFiltro(LocalDate.of(2026, 3, 20), LocalDate.of(2026, 3, 10)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-13-01", "2026-02-30", "01/03/2026", "texto"})
    void dataInicialInvalidaERecusadaSemLer(String data) {
        FieldValidationException erro = assertThrows(FieldValidationException.class,
                () -> service.exportarLista(data, "2026-03-31"));
        assertEquals("dataInicial", erro.getField());
        assertEquals("Informe a data inicial no formato AAAA-MM-DD.", erro.getMessage());
        verifyNoInteractions(diaRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-13-01", "2026-02-30", "01/03/2026", "texto"})
    void dataFinalInvalidaERecusadaSemLer(String data) {
        FieldValidationException erro = assertThrows(FieldValidationException.class,
                () -> service.exportarLista("2026-03-01", data));
        assertEquals("dataFinal", erro.getField());
        assertEquals("Informe a data final no formato AAAA-MM-DD.", erro.getMessage());
        verifyNoInteractions(diaRepository);
    }

    @Test
    void comAsDuasInvalidasARecusaEDaInicial() {
        FieldValidationException erro = assertThrows(FieldValidationException.class,
                () -> service.exportarLista("x", "y"));
        assertEquals("dataInicial", erro.getField());
        assertEquals("Informe a data inicial no formato AAAA-MM-DD.", erro.getMessage());
    }
}
