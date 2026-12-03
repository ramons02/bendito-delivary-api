package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.convention.TestBean;

/**
 * Ponta a ponta de API do {@code GET /api/v1/dias/encerrados} da HU-009, com o
 * relógio do servidor fixado em 2026-12-01 no fuso do restaurante e a massa padrão
 * do guia rápido inserida no banco.
 */
class HistoricoControllerIT extends DiaIntegrationTestBase {

    private static final String INICIAL_INVALIDA = "[dataInicial] Informe a data inicial no formato AAAA-MM-DD.";
    private static final String FINAL_INVALIDA = "[dataFinal] Informe a data final no formato AAAA-MM-DD.";
    private static final Set<String> CAMPOS_DO_ITEM = Set.of("id", "dataInicio", "horaInicio", "encerradoEm",
            "totalLancamentos", "totalEntradas", "totalDespesas", "totalSangrias", "resultado", "diferenca",
            "situacao");

    @TestBean
    Clock relogio;

    static Clock relogio() {
        // 12:00 de 2026-12-01 em São Paulo.
        return Clock.fixed(Instant.parse("2026-12-01T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    }

    private Long d14;
    private Long d15;
    private Long d16;
    private Long d17;

    /** Massa padrão: dia 17 e dia 16 com os valores do exemplo do contrato. */
    private void massaPadrao() {
        d14 = inserirDiaEncerrado("2026-11-20", "08:00", "2026-11-20T21:00:00-03:00", "0.00");
        lancarNoDia(d14, "VENDA", "30.00", null);
        lancarNoDia(d14, "SAIDA", "80.00", "COMPRA_INSUMOS");
        d15 = inserirDiaEncerrado("2026-11-28", "08:10", "2026-11-29T00:30:00-03:00", null);
        lancarNoDia(d15, "VENDA", "45.00", null);
        d16 = inserirDiaEncerrado("2026-11-29", "08:02", "2026-11-29T22:10:05-03:00", "-3.00");
        lancarNoDia(d16, "VENDA", "600.00", null);
        lancarNoDia(d16, "VENDA", "10.00", null);
        lancarNoDia(d16, "SAIDA", "95.50", "COMPRA_INSUMOS");
        estornados(d16, 6);
        d17 = inserirDiaEncerrado("2026-11-30", "08:15", "2026-11-30T23:48:12-03:00", "5.00");
        lancarNoDia(d17, "VENDA", "800.00", null);
        lancarNoDia(d17, "VENDA", "42.50", null);
        lancarNoDia(d17, "SAIDA", "100.00", "COMPRA_INSUMOS");
        lancarNoDia(d17, "SAIDA", "20.00", "PAGAMENTO_MOTOBOY");
        lancarNoDia(d17, "SAIDA", "50.00", "SANGRIA");
        estornados(d17, 7);
    }

    /** Vendas estornadas: contam em totalLancamentos e não entram em nenhuma soma. */
    private void estornados(Long dia, int quantidade) {
        for (int i = 0; i < quantidade; i++) {
            Long id = lancarNoDia(dia, "VENDA", "1000.00", null);
            jdbc.update("UPDATE lancamento SET estornado_em = now() WHERE id = ?", id);
        }
    }

    private ResponseEntity<Map> listar(String consulta) {
        return restTemplate.getForEntity(URI.create(url(ENCERRADOS) + consulta), Map.class);
    }

    private static String q(String nome, String valor) {
        return nome + "=" + URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> itens(ResponseEntity<Map> resposta) {
        return (List<Map<String, Object>>) resposta.getBody().get("itens");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> totais(ResponseEntity<Map> resposta) {
        return (Map<String, Object>) resposta.getBody().get("totais");
    }

    private List<Long> ids(ResponseEntity<Map> resposta) {
        return itens(resposta).stream().map(i -> ((Number) i.get("id")).longValue()).toList();
    }

    private static Map<String, Object> totaisEsperados(int dias, String entradas, String despesas,
                                                       String sangrias, String resultado) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("quantidadeDias", dias);
        m.put("totalEntradas", entradas);
        m.put("totalDespesas", despesas);
        m.put("totalSangrias", sangrias);
        m.put("resultado", resultado);
        return m;
    }

    @Test
    void historicoVazio() {
        var resposta = listar("");

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(Set.of("hoje", "historicoVazio", "totais", "itens"), resposta.getBody().keySet());
        assertEquals("2026-12-01", resposta.getBody().get("hoje"));
        assertEquals(true, resposta.getBody().get("historicoVazio"));
        assertTrue(itens(resposta).isEmpty());
        assertEquals(totaisEsperados(0, "0.00", "0.00", "0.00", "0.00"), totais(resposta));
    }

    @Test
    void exemploDoContratoComAsDuasDatas() {
        massaPadrao();

        var resposta = listar("?dataInicial=2026-11-29&dataFinal=2026-11-30");

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals("2026-12-01", resposta.getBody().get("hoje"));
        assertEquals(false, resposta.getBody().get("historicoVazio"));
        assertEquals(totaisEsperados(2, "1452.50", "215.50", "50.00", "1237.00"), totais(resposta));
        assertEquals(List.of(d17, d16), ids(resposta));

        Map<String, Object> item17 = itens(resposta).get(0);
        assertTrue(item17.keySet().containsAll(CAMPOS_DO_ITEM), item17.keySet().toString());
        assertEquals("2026-11-30", item17.get("dataInicio"));
        assertEquals("08:15:00", item17.get("horaInicio"));
        assertEquals("2026-11-30T23:48:12-03:00", item17.get("encerradoEm"));
        assertEquals(12, item17.get("totalLancamentos"));
        assertEquals("842.50", item17.get("totalEntradas"));
        assertEquals("120.00", item17.get("totalDespesas"));
        assertEquals("50.00", item17.get("totalSangrias"));
        assertEquals("722.50", item17.get("resultado"));
        assertEquals("5.00", item17.get("diferenca"));
        assertEquals("SOBRA", item17.get("situacao"));

        Map<String, Object> item16 = itens(resposta).get(1);
        assertEquals("2026-11-29", item16.get("dataInicio"));
        assertEquals("08:02:00", item16.get("horaInicio"));
        assertEquals("2026-11-29T22:10:05-03:00", item16.get("encerradoEm"));
        assertEquals(9, item16.get("totalLancamentos"));
        assertEquals("610.00", item16.get("totalEntradas"));
        assertEquals("95.50", item16.get("totalDespesas"));
        assertEquals("0.00", item16.get("totalSangrias"));
        assertEquals("514.50", item16.get("resultado"));
        assertEquals("-3.00", item16.get("diferenca"));
        assertEquals("FALTA", item16.get("situacao"));
    }

    @Test
    void semParametrosTodosOsDiasComOsCamposDaHu002() {
        massaPadrao();

        var resposta = listar("");

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(List.of(d17, d16, d15, d14), ids(resposta));
        for (Map<String, Object> item : itens(resposta)) {
            assertTrue(item.keySet().containsAll(CAMPOS_DO_ITEM), item.keySet().toString());
            assertEquals("ENCERRADO", item.get("estado"));
            assertEquals(true, item.get("ativo"));
            assertEquals(false, item.get("iniciadoEmDataAnterior"));
        }
        Map<String, Object> item15 = itens(resposta).get(2);
        assertEquals("2026-11-29T00:30:00-03:00", item15.get("encerradoEm"));
        assertTrue(item15.containsKey("diferenca"));
        assertEquals(null, item15.get("diferenca"));
        assertTrue(item15.containsKey("situacao"));
        assertEquals(null, item15.get("situacao"));
        Map<String, Object> item14 = itens(resposta).get(3);
        assertEquals("0.00", item14.get("diferenca"));
        assertEquals("EXATO", item14.get("situacao"));
        assertEquals("-50.00", item14.get("resultado"));
        assertEquals(totaisEsperados(4, "1527.50", "295.50", "50.00", "1232.00"), totais(resposta));

        // Os campos da HU-002 são os mesmos lidos pela classe da listagem mínima.
        DiaDTO minimo = historico().getBody().itens().get(0);
        Map<String, Object> item17 = itens(resposta).get(0);
        assertEquals(minimo.getId(), ((Number) item17.get("id")).longValue());
        assertEquals(minimo.getDataInicio(), item17.get("dataInicio"));
        assertEquals(minimo.getHoraInicio(), item17.get("horaInicio"));
        assertEquals(minimo.getEncerradoEm(), item17.get("encerradoEm"));
        assertEquals(minimo.getTotalLancamentos(), ((Number) item17.get("totalLancamentos")).longValue());
        assertEquals(minimo.getTotalEntradas(), item17.get("totalEntradas"));
        assertEquals(minimo.getTotalDespesas(), item17.get("totalDespesas"));
        assertEquals(minimo.getTotalSangrias(), item17.get("totalSangrias"));
        assertEquals(minimo.getResultado(), item17.get("resultado"));
    }

    @Test
    void periodoSemDiasEDatasInvertidas() {
        massaPadrao();

        for (String consulta : List.of("?dataInicial=2026-10-01&dataFinal=2026-10-31",
                "?dataInicial=2026-11-30&dataFinal=2026-11-20")) {
            var resposta = listar(consulta);

            assertEquals(200, resposta.getStatusCode().value(), consulta);
            assertTrue(itens(resposta).isEmpty(), consulta);
            assertEquals(false, resposta.getBody().get("historicoVazio"), consulta);
            assertEquals(totaisEsperados(0, "0.00", "0.00", "0.00", "0.00"), totais(resposta), consulta);
        }
    }

    @Test
    void umaPontaSoParametroVazioEDesconhecido() {
        massaPadrao();

        assertEquals(List.of(d17, d16), ids(listar("?dataInicial=2026-11-29")));
        assertEquals(List.of(d15, d14), ids(listar("?dataFinal=2026-11-28")));
        assertEquals(List.of(d17, d16, d15, d14), ids(listar("?dataInicial=")));
        assertEquals(List.of(d17, d16, d15, d14), ids(listar("?dataInicial=&dataFinal=")));
        assertEquals(List.of(d17, d16, d15, d14), ids(listar("?desconhecido=abc&pagina=2")));
        assertEquals(List.of(d16), ids(listar("?dataInicial=2026-11-29&dataFinal=2026-11-29")));
        assertEquals(List.of(d15), ids(listar("?dataInicial=2026-11-28&dataFinal=2026-11-28")));
    }

    @Test
    void dataInicialInvalidaResponde400ComAMensagemFixa() {
        for (String valor : List.of("2026-02-30", "01/12/2026", "2026-1-5", "abc", " 2026-12-01",
                "٢٠٢٦-١٢-٠١", "20260-12-01")) {
            var resposta = listar("?" + q("dataInicial", valor));

            assertEquals(400, resposta.getStatusCode().value(), valor);
            assertEquals(INICIAL_INVALIDA, resposta.getBody().get("message"), valor);
        }
    }

    @Test
    void dataFinalInvalidaResponde400DepoisDaInicial() {
        var soFinal = listar("?dataInicial=2026-11-01&dataFinal=2026-13-01");
        assertEquals(400, soFinal.getStatusCode().value());
        assertEquals(FINAL_INVALIDA, soFinal.getBody().get("message"));

        var asDuas = listar("?dataInicial=2026-02-30&dataFinal=abc");
        assertEquals(400, asDuas.getStatusCode().value());
        assertEquals(INICIAL_INVALIDA, asDuas.getBody().get("message"));

        var repetido = listar("?dataInicial=2026-11-01&dataInicial=2026-11-02");
        assertEquals(400, repetido.getStatusCode().value());
        assertEquals(INICIAL_INVALIDA, repetido.getBody().get("message"));
    }

    @Test
    void nuncaRespondeErroInterno() {
        massaPadrao();
        Set<Integer> status = List.of("", "?dataInicial=", "?dataInicial=%00", "?dataFinal=9999-12-31",
                "?dataInicial=0001-01-01", "?dataInicial=2026-11-29&dataFinal=2026-11-28", "?dataFinal=x")
                .stream().map(c -> listar(c).getStatusCode().value()).collect(Collectors.toSet());

        assertFalse(status.contains(500), status.toString());
    }
}
