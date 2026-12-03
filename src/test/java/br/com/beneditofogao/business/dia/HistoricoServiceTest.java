package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@ExtendWith(MockitoExtension.class)
class HistoricoServiceTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-01T15:00:00Z"), FUSO);

    @Mock IDiaRepository repository;

    private HistoricoService service(Clock relogio) {
        return new HistoricoService(repository, new HistoricoValidation(), new HistoricoMapper(), relogio);
    }

    private static IDiaRepository.DiaComResumo dia(long id, String dataInicio, String diferenca,
                                                   long lancamentos, String entradas, String despesas,
                                                   String sangrias) {
        DiaModel dia = new DiaModel();
        dia.setId(id);
        dia.setAtivo(true);
        dia.setEstado(EstadoDia.ENCERRADO);
        dia.setDataInicio(LocalDate.parse(dataInicio));
        dia.setHoraInicio(LocalTime.of(8, 15));
        dia.setEncerradoEm(OffsetDateTime.parse(dataInicio + "T23:48:12-03:00"));
        dia.setDiferenca(diferenca == null ? null : new BigDecimal(diferenca));
        BigDecimal e = new BigDecimal(entradas);
        BigDecimal d = new BigDecimal(despesas);
        return new IDiaRepository.DiaComResumo(dia,
                new DiaResumo(lancamentos, e, d, new BigDecimal(sangrias), e.subtract(d)));
    }

    @Test
    void totaisSaoASomaDosItensComCentavosExatos() {
        when(repository.listarEncerradosComResumo(PeriodoFiltro.semFiltro())).thenReturn(List.of(
                dia(17, "2026-11-30", "5.00", 12, "842.50", "120.00", "50.00"),
                dia(16, "2026-11-29", "-3.00", 9, "610.00", "95.50", "0.00"),
                dia(15, "2026-11-28", null, 1, "0.01", "0.02", "0.03")));
        when(repository.existeDiaEncerrado()).thenReturn(true);

        HistoricoDTO dto = service(RELOGIO).listar(null, null);

        assertEquals(3, dto.totais().quantidadeDias());
        assertEquals("1452.51", dto.totais().totalEntradas());
        assertEquals("215.52", dto.totais().totalDespesas());
        assertEquals("50.03", dto.totais().totalSangrias());
        assertEquals("1236.99", dto.totais().resultado());
        assertFalse(dto.historicoVazio());
        assertEquals("2026-12-01", dto.hoje());
    }

    @Test
    void itemLevaOsCamposDaHu002EADiferenca() {
        when(repository.listarEncerradosComResumo(PeriodoFiltro.semFiltro())).thenReturn(List.of(
                dia(17, "2026-11-30", "5.00", 12, "842.50", "120.00", "50.00")));
        when(repository.existeDiaEncerrado()).thenReturn(true);

        HistoricoItemDTO item = service(RELOGIO).listar("", "").itens().get(0);

        assertEquals(17L, item.id());
        assertTrue(item.ativo());
        assertEquals("2026-11-30", item.dataInicio());
        assertEquals("08:15:00", item.horaInicio());
        assertEquals("ENCERRADO", item.estado());
        assertEquals("2026-11-30T23:48:12-03:00", item.encerradoEm());
        assertFalse(item.iniciadoEmDataAnterior());
        assertEquals(12L, item.totalLancamentos());
        assertEquals("842.50", item.totalEntradas());
        assertEquals("120.00", item.totalDespesas());
        assertEquals("50.00", item.totalSangrias());
        assertEquals("722.50", item.resultado());
        assertEquals("5.00", item.diferenca());
        assertEquals("SOBRA", item.situacao());
    }

    @Test
    void situacaoPeloSinalDaDiferencaENulaSemConferencia() {
        when(repository.listarEncerradosComResumo(PeriodoFiltro.semFiltro())).thenReturn(List.of(
                dia(4, "2026-11-30", "5.00", 0, "0", "0", "0"),
                dia(3, "2026-11-29", "-3.00", 0, "0", "0", "0"),
                dia(2, "2026-11-28", "0.00", 0, "0", "0", "0"),
                dia(1, "2026-11-27", null, 0, "0", "0", "0")));
        when(repository.existeDiaEncerrado()).thenReturn(true);

        List<HistoricoItemDTO> itens = service(RELOGIO).listar(null, null).itens();

        assertEquals("SOBRA", itens.get(0).situacao());
        assertEquals("FALTA", itens.get(1).situacao());
        assertEquals("-3.00", itens.get(1).diferenca());
        assertEquals("EXATO", itens.get(2).situacao());
        assertEquals("0.00", itens.get(2).diferenca());
        assertNull(itens.get(3).situacao());
        assertNull(itens.get(3).diferenca());
    }

    @Test
    void listaVaziaComTotaisZeradosEHistoricoVazio() {
        when(repository.listarEncerradosComResumo(PeriodoFiltro.semFiltro())).thenReturn(List.of());
        when(repository.existeDiaEncerrado()).thenReturn(false);

        HistoricoDTO dto = service(RELOGIO).listar(null, null);

        assertTrue(dto.historicoVazio());
        assertTrue(dto.itens().isEmpty());
        assertEquals(0, dto.totais().quantidadeDias());
        assertEquals("0.00", dto.totais().totalEntradas());
        assertEquals("0.00", dto.totais().totalDespesas());
        assertEquals("0.00", dto.totais().totalSangrias());
        assertEquals("0.00", dto.totais().resultado());
    }

    @Test
    void periodoSemDiasComHistoricoExistente() {
        PeriodoFiltro filtro = new PeriodoFiltro(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31));
        when(repository.listarEncerradosComResumo(filtro)).thenReturn(List.of());
        when(repository.existeDiaEncerrado()).thenReturn(true);

        HistoricoDTO dto = service(RELOGIO).listar("2026-10-01", "2026-10-31");

        assertFalse(dto.historicoVazio());
        assertTrue(dto.itens().isEmpty());
        assertEquals("0.00", dto.totais().resultado());
    }

    @Test
    void resultadoNegativoComSinal() {
        when(repository.listarEncerradosComResumo(PeriodoFiltro.semFiltro())).thenReturn(List.of(
                dia(1, "2026-11-30", null, 2, "10.00", "60.00", "0.00")));
        when(repository.existeDiaEncerrado()).thenReturn(true);

        HistoricoDTO dto = service(RELOGIO).listar(null, null);

        assertEquals("-50.00", dto.itens().get(0).resultado());
        assertEquals("-50.00", dto.totais().resultado());
    }

    @Test
    void somaQuatrocentosDiasNoTetoSemPerda() {
        List<IDiaRepository.DiaComResumo> dias = new ArrayList<>();
        for (int i = 0; i < 400; i++) {
            dias.add(dia(i + 1, "2026-01-01", "0.00", 1, "99999.99", "0.00", "0.00"));
        }
        when(repository.listarEncerradosComResumo(PeriodoFiltro.semFiltro())).thenReturn(dias);
        when(repository.existeDiaEncerrado()).thenReturn(true);

        HistoricoDTO dto = service(RELOGIO).listar(null, null);

        assertEquals(400, dto.totais().quantidadeDias());
        assertEquals("39999996.00", dto.totais().totalEntradas());
        assertEquals("39999996.00", dto.totais().resultado());
    }

    @Test
    void hojeVemDoFusoDoRestaurantePertoDaMeiaNoite() {
        when(repository.listarEncerradosComResumo(PeriodoFiltro.semFiltro())).thenReturn(List.of());
        when(repository.existeDiaEncerrado()).thenReturn(false);

        // 02:59 UTC do dia 2 ainda é 23:59 do dia 1 em São Paulo.
        Clock antes = Clock.fixed(Instant.parse("2026-12-02T02:59:00Z"), FUSO);
        Clock depois = Clock.fixed(Instant.parse("2026-12-02T03:00:00Z"), FUSO);

        assertEquals("2026-12-01", service(antes).listar(null, null).hoje());
        assertEquals("2026-12-02", service(depois).listar(null, null).hoje());
    }

    @Test
    void lePrimeiroAListaDepoisAExistencia() {
        PeriodoFiltro filtro = new PeriodoFiltro(LocalDate.of(2026, 11, 29), null);
        when(repository.listarEncerradosComResumo(filtro)).thenReturn(List.of());
        when(repository.existeDiaEncerrado()).thenReturn(true);

        service(RELOGIO).listar("2026-11-29", null);

        InOrder ordem = inOrder(repository);
        ordem.verify(repository).listarEncerradosComResumo(filtro);
        ordem.verify(repository).existeDiaEncerrado();
    }

    @Test
    void dataInvalidaNaoChamaORepositorio() {
        HistoricoService service = service(RELOGIO);

        var inicial = assertThrows(FieldValidationException.class, () -> service.listar("2026-02-30", "abc"));
        var fim = assertThrows(FieldValidationException.class, () -> service.listar(null, "01/12/2026"));

        assertEquals("dataInicial", inicial.getField());
        assertEquals(HistoricoValidation.DATA_INICIAL_INVALIDA, inicial.getMessage());
        assertEquals("dataFinal", fim.getField());
        assertEquals(HistoricoValidation.DATA_FINAL_INVALIDA, fim.getMessage());
        verifyNoInteractions(repository);
    }

    @Test
    void listarAbreTransacaoSomenteLeituraRepeatableRead() throws NoSuchMethodException {
        Method listar = HistoricoService.class.getMethod("listar", String.class, String.class);
        Transactional transacao = listar.getAnnotation(Transactional.class);

        assertTrue(transacao.readOnly());
        assertEquals(Isolation.REPEATABLE_READ, transacao.isolation());
        assertEquals(Propagation.REQUIRED, transacao.propagation());
    }
}
