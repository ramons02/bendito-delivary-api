package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Consulta do histórico (HU-009) contra PostgreSQL real: estado, ordem, filtro pela
 * data de início, somas do Artigo VIII por dia, contagem e diferença do fechamento.
 */
class HistoricoRepositoryIT extends DiaIntegrationTestBase {

    @Autowired
    IDiaRepository repository;

    private List<Long> ids(PeriodoFiltro filtro) {
        return repository.listarEncerradosComResumo(filtro).stream().map(item -> item.dia().getId()).toList();
    }

    private static PeriodoFiltro periodo(String inicial, String fim) {
        return new PeriodoFiltro(inicial == null ? null : LocalDate.parse(inicial),
                fim == null ? null : LocalDate.parse(fim));
    }

    /** Massa padrão do guia rápido: dias 14, 15, 16 e 17, nesta ordem de inserção. */
    private List<Long> massaPadrao() {
        Long d14 = inserirDiaEncerrado("2026-11-20", "08:00", "2026-11-20T21:00:00-03:00", "0.00");
        Long d15 = inserirDiaEncerrado("2026-11-28", "08:10", "2026-11-29T00:30:00-03:00", null);
        Long d16 = inserirDiaEncerrado("2026-11-29", "08:02", "2026-11-29T22:10:05-03:00", "-3.00");
        Long d17 = inserirDiaEncerrado("2026-11-30", "08:15", "2026-11-30T23:48:12-03:00", "5.00");
        return List.of(d14, d15, d16, d17);
    }

    @Test
    void soDiasEncerradosNaOrdemDoEncerramentoComDesempatePorId() {
        List<Long> m = massaPadrao();
        Long empateA = inserirDiaEncerrado("2026-11-10", "08:00", "2026-11-10T20:00:00-03:00", null);
        Long empateB = inserirDiaEncerrado("2026-11-10", "08:00", "2026-11-10T20:00:00-03:00", null);
        Long emAndamento = criarDiaAtual().getId();
        lancar(emAndamento, "VENDA", "999.00");

        List<Long> ids = ids(PeriodoFiltro.semFiltro());

        assertEquals(List.of(m.get(3), m.get(2), m.get(1), m.get(0), empateB, empateA), ids);
        assertFalse(ids.contains(emAndamento));
    }

    @Test
    void filtraPelaDataDeInicioComAsDuasPontasIncluidas() {
        List<Long> m = massaPadrao();

        assertEquals(List.of(m.get(3), m.get(2)), ids(periodo("2026-11-29", "2026-11-30")));
        assertEquals(List.of(m.get(3), m.get(2)), ids(periodo("2026-11-29", null)));
        assertEquals(List.of(m.get(1), m.get(0)), ids(periodo(null, "2026-11-28")));
        assertEquals(List.of(m.get(3), m.get(2), m.get(1), m.get(0)), ids(periodo(null, null)));
        assertEquals(List.of(), ids(periodo("2026-10-01", "2026-10-31")));
        assertEquals(List.of(), ids(periodo("2026-11-30", "2026-11-20")));
    }

    @Test
    void diaIniciadoAntesDaMeiaNoiteEEncerradoDepoisEFiltradoPelaDataDeInicio() {
        List<Long> m = massaPadrao();

        assertEquals(List.of(m.get(2)), ids(periodo("2026-11-29", "2026-11-29")));
        assertEquals(List.of(m.get(1)), ids(periodo("2026-11-28", "2026-11-28")));
    }

    @Test
    void somaPorDiaPeloArtigoOitoEContaTodosOsLancamentos() {
        Long dia = inserirDiaEncerrado("2026-11-30", "08:15", "2026-11-30T23:48:12-03:00", "5.00");
        lancarNoDia(dia, "VENDA", "800.00", null);
        lancarNoDia(dia, "VENDA", "42.50", null);
        lancarNoDia(dia, "SAIDA", "100.00", "COMPRA_INSUMOS");
        lancarNoDia(dia, "SAIDA", "20.00", "PAGAMENTO_MOTOBOY");
        lancarNoDia(dia, "SAIDA", "50.00", "SANGRIA");
        Long estornada = lancarNoDia(dia, "VENDA", "70.00", null);
        jdbc.update("UPDATE lancamento SET estornado_em = now() WHERE id = ?", estornada);
        Long semLancamento = inserirDiaEncerrado("2026-11-29", "08:02", "2026-11-29T22:10:05-03:00", "-3.00");
        Long outroDia = criarDiaAtual().getId();
        lancar(outroDia, "VENDA", "1000.00");

        List<IDiaRepository.DiaComResumo> itens = repository.listarEncerradosComResumo(PeriodoFiltro.semFiltro());

        assertEquals(2, itens.size());
        DiaResumo resumo = itens.get(0).resumo();
        assertEquals(dia, itens.get(0).dia().getId());
        assertEquals(6L, resumo.totalLancamentos());
        assertEquals(0, new BigDecimal("842.50").compareTo(resumo.totalEntradas()));
        assertEquals(0, new BigDecimal("120.00").compareTo(resumo.totalDespesas()));
        assertEquals(0, new BigDecimal("50.00").compareTo(resumo.totalSangrias()));
        assertEquals(0, new BigDecimal("722.50").compareTo(resumo.resultado()));

        DiaResumo vazio = itens.get(1).resumo();
        assertEquals(semLancamento, itens.get(1).dia().getId());
        assertEquals(0L, vazio.totalLancamentos());
        assertEquals(0, BigDecimal.ZERO.compareTo(vazio.totalEntradas()));
        assertEquals(0, BigDecimal.ZERO.compareTo(vazio.totalDespesas()));
        assertEquals(0, BigDecimal.ZERO.compareTo(vazio.totalSangrias()));
        assertEquals(0, BigDecimal.ZERO.compareTo(vazio.resultado()));
    }

    @Test
    void leADiferencaGravadaNoFechamentoENulaSemValorContado() {
        List<Long> m = massaPadrao();

        List<IDiaRepository.DiaComResumo> itens = repository.listarEncerradosComResumo(PeriodoFiltro.semFiltro());

        assertEquals(m.get(3), itens.get(0).dia().getId());
        assertEquals(new BigDecimal("5.00"), itens.get(0).dia().getDiferenca());
        assertEquals(new BigDecimal("-3.00"), itens.get(1).dia().getDiferenca());
        assertNull(itens.get(2).dia().getDiferenca());
        assertEquals(new BigDecimal("0.00"), itens.get(3).dia().getDiferenca());
        OffsetDateTime encerrado = itens.get(0).dia().getEncerradoEm();
        assertEquals(OffsetDateTime.parse("2026-11-30T23:48:12-03:00"), encerrado);
    }

    @Test
    void existeDiaEncerradoIndependenteDoDiaEmAndamento() {
        Long emAndamento = criarDiaAtual().getId();
        lancar(emAndamento, "VENDA", "10.00");
        assertFalse(repository.existeDiaEncerrado());

        inserirDiaEncerrado("2026-11-20", "08:00", "2026-11-20T21:00:00-03:00", null);

        assertTrue(repository.existeDiaEncerrado());
    }
}
