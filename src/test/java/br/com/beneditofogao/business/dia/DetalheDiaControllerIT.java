package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Contrato de {@code GET /api/v1/dias/{diaId}/detalhe} (HU-010): todos os campos,
 * valores com duas casas, o 404 de dia não encontrado ou identificador inválido, o
 * 422 do dia em andamento e o dia encerrado sem conferência.
 */
class DetalheDiaControllerIT extends DiaIntegrationTestBase {

    private static final Set<String> CAMPOS = Set.of("diaId", "estado", "dataInicio", "horaInicio",
            "encerradoEm", "resumo", "fechamento", "movimentacoes", "itensVendidos", "itensVendidosTotal",
            "pedidos");

    private static final Set<String> CAMPOS_FECHAMENTO =
            Set.of("trocoInicial", "valorEsperado", "valorContado", "diferenca", "situacao");

    private static final String DUAS_CASAS = "-?\\d+\\.\\d{2}";

    private List<Map<String, Object>> fotografia() {
        return jdbc.queryForList("""
                SELECT 'dia' AS tabela, id, estado AS a, encerrado_em::text AS b, ativo::text AS c,
                       diferenca::text AS d
                FROM dia
                UNION ALL
                SELECT 'lancamento', id, valor::text, tipo, ativo::text, estornado_em::text FROM lancamento
                ORDER BY 1, 2
                """);
    }

    @Test
    @SuppressWarnings("unchecked")
    void respondeTodosOsCamposDoContratoComDuasCasas() {
        // Dia do exemplo da HU-006: dinheiro em gaveta 55.00; troco 50.00 e contado 110.00 dão sobra de 5.00.
        DiaDTO dia = diaDoExemplo();
        registrarSaida(dia.getId(), "15.00", "SANGRIA", "GAVETA");
        registrarVenda(dia.getId(), "15.00", "DINHEIRO");
        encerrarConferindo(dia.getId(), "110.00", "50.00");

        ResponseEntity<Map> resposta = detalheComoMapa(dia.getId());

        assertEquals(HttpStatus.OK, resposta.getStatusCode());
        Map<String, Object> corpo = resposta.getBody();
        assertNotNull(corpo);
        assertEquals(CAMPOS, corpo.keySet());
        assertInstanceOf(Number.class, corpo.get("diaId"));
        assertEquals(dia.getId().longValue(), ((Number) corpo.get("diaId")).longValue());
        assertEquals("ENCERRADO", corpo.get("estado"));
        assertEquals(dia.getDataInicio(), corpo.get("dataInicio"));
        assertEquals(dia.getHoraInicio(), corpo.get("horaInicio"));
        assertTrue(((String) corpo.get("horaInicio")).matches("\\d{2}:\\d{2}:\\d{2}"));
        String encerradoEm = (String) corpo.get("encerradoEm");
        assertTrue(encerradoEm.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}[+-]\\d{2}:\\d{2}"), encerradoEm);

        Map<String, Object> resumo = (Map<String, Object>) corpo.get("resumo");
        assertEquals("ENCERRADO", resumo.get("estado"));
        assertEquals("55.00", resumo.get("dinheiroEmGaveta"));
        assertEquals("145.00", resumo.get("totalEntradas"));

        Map<String, Object> fechamento = (Map<String, Object>) corpo.get("fechamento");
        assertEquals(CAMPOS_FECHAMENTO, fechamento.keySet());
        assertEquals("50.00", fechamento.get("trocoInicial"));
        assertEquals("105.00", fechamento.get("valorEsperado"));
        assertEquals("110.00", fechamento.get("valorContado"));
        assertEquals("5.00", fechamento.get("diferenca"));
        assertEquals("SOBRA", fechamento.get("situacao"));
        for (String campo : List.of("trocoInicial", "valorEsperado", "valorContado", "diferenca")) {
            assertTrue(((String) fechamento.get(campo)).matches(DUAS_CASAS), campo);
        }

        List<Map<String, Object>> movimentacoes = (List<Map<String, Object>>) corpo.get("movimentacoes");
        assertEquals(5, movimentacoes.size());
        for (Map<String, Object> movimentacao : movimentacoes) {
            assertTrue(((String) movimentacao.get("valor")).matches(DUAS_CASAS));
            assertEquals(false, movimentacao.get("estornado"));
            assertTrue(movimentacao.containsKey("estornadoEm"));
        }

        assertEquals(List.of(), corpo.get("itensVendidos"));
        assertEquals(Map.of("quantidade", 0, "valor", "0.00"), corpo.get("itensVendidosTotal"));
        assertEquals(List.of(), corpo.get("pedidos"));
    }

    @Test
    void faltaEExatoComSinalEDuasCasas() {
        Long falta = criarDiaAtual().getId();
        registrarVenda(falta, "55.00", "DINHEIRO");
        encerrarConferindo(falta, "100.00", "50.00");

        Long exato = criarDiaAtual().getId();
        registrarVenda(exato, "55.00", "DINHEIRO");
        encerrarConferindo(exato, "105.00", "50.00");

        assertEquals(new FechamentoDetalheDTO("50.00", "105.00", "100.00", "-5.00", "FALTA"),
                detalhe(falta).getBody().fechamento());
        assertEquals(new FechamentoDetalheDTO("50.00", "105.00", "105.00", "0.00", "EXATO"),
                detalhe(exato).getBody().fechamento());
    }

    @Test
    void trocoDeixadoEmBrancoSaiComoZero() {
        Long dia = criarDiaAtual().getId();
        registrarVenda(dia, "20.00", "DINHEIRO");
        encerrarConferindo(dia, "20.00", null);

        FechamentoDetalheDTO fechamento = detalhe(dia).getBody().fechamento();

        assertEquals(new FechamentoDetalheDTO("0.00", "20.00", "20.00", "0.00", "EXATO"), fechamento);
    }

    @Test
    @SuppressWarnings("unchecked")
    void diaEncerradoSemConferenciaTemOFechamentoNulo() {
        // Dado anterior à HU-008, gravado direto no banco.
        Long dia = inserirDiaEncerrado("2026-11-20", "09:00", "2026-11-20T22:00:00-03:00", null);
        lancarNoDia(dia, "VENDA", "30.00", null);

        ResponseEntity<Map> resposta = detalheComoMapa(dia);

        assertEquals(HttpStatus.OK, resposta.getStatusCode());
        Map<String, Object> fechamento = (Map<String, Object>) resposta.getBody().get("fechamento");
        assertEquals(CAMPOS_FECHAMENTO, fechamento.keySet());
        fechamento.values().forEach(valor -> assertNull(valor));
        Map<String, Object> resumo = (Map<String, Object>) resposta.getBody().get("resumo");
        assertEquals("30.00", resumo.get("totalEntradas"));
        assertEquals(1, ((List<?>) resposta.getBody().get("movimentacoes")).size());
        assertEquals("2026-11-20", resposta.getBody().get("dataInicio"));
        assertEquals("09:00:00", resposta.getBody().get("horaInicio"));
        assertEquals("2026-11-20T22:00:00-03:00", resposta.getBody().get("encerradoEm"));
    }

    @Test
    void zerosAEsquerdaRespondemOMesmoDia() {
        Long dia = criarDiaAtual().getId();
        registrarVenda(dia, "9.90", "PIX");
        encerrarConferindo(dia, "0", null);

        for (String diaId : List.of("0" + dia, "00" + dia)) {
            ResponseEntity<DetalheDiaDTO> resposta = detalhe(diaId);
            assertEquals(HttpStatus.OK, resposta.getStatusCode(), diaId);
            assertEquals(dia, resposta.getBody().diaId());
            assertEquals("9.90", resposta.getBody().resumo().totalEntradas());
        }
    }

    @Test
    void diaInexistenteRespondeNaoEncontrado() {
        Long dia = inserirDiaEncerrado("2026-11-20", "09:00", "2026-11-20T22:00:00-03:00", "0");

        ResponseEntity<Map> resposta = detalheComoMapa(dia + 1000);

        assertEquals(HttpStatus.NOT_FOUND, resposta.getStatusCode());
        assertEquals("Dia não encontrado.", resposta.getBody().get("mensagem"));
        assertEquals(false, resposta.getBody().get("sucesso"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "atual", "+17", "-1", "99999999999999999999"})
    void formatoInvalidoRespondeNaoEncontradoSemCriarDia(String diaId) {
        inserirDiaEncerrado("2026-11-20", "09:00", "2026-11-20T22:00:00-03:00", "0");
        long dias = contarDias();

        ResponseEntity<Map> resposta = detalheComoMapa(diaId);

        assertEquals(HttpStatus.NOT_FOUND, resposta.getStatusCode(), diaId);
        assertEquals("Dia não encontrado.", resposta.getBody().get("mensagem"));
        assertEquals(dias, contarDias());
    }

    @Test
    void diaEmAndamentoResponde422SemAlterarNada() {
        Long dia = criarDiaAtual().getId();
        registrarVenda(dia, "20.00", "DINHEIRO");
        List<Map<String, Object>> antes = fotografia();

        ResponseEntity<Map> resposta = detalheComoMapa(dia);

        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, resposta.getStatusCode());
        Map<String, Object> corpo = resposta.getBody();
        assertEquals(false, corpo.get("sucesso"));
        assertEquals("Este dia ainda não foi encerrado.", corpo.get("mensagem"));
        assertNull(corpo.get("dados"));
        assertEquals(List.of("Este dia ainda não foi encerrado."), corpo.get("erros"));
        assertEquals(antes, fotografia());
        assertEquals("EM_ANDAMENTO", estadoDoDia(dia));
    }
}
