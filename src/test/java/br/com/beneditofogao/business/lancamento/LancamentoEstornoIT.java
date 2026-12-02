package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.sql.Date;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** Ponta a ponta do estorno de uma movimentação, com PostgreSQL real. */
class LancamentoEstornoIT extends LancamentoIntegrationTestBase {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final String DIA_ENCERRADO =
            "Este dia está encerrado e não aceita lançamentos. A tela foi atualizada para o dia em andamento.";

    private Long registrarId(Long diaId, Map<String, Object> corpo) {
        return registrar(diaId, corpo).getBody().getId();
    }

    private List<Map<String, Object>> linhas(Long diaId) {
        return jdbc.queryForList("SELECT * FROM lancamento WHERE dia_id = ? ORDER BY id", diaId);
    }

    @Test
    void estornaAVendaEDevolveOLancamentoMarcado() {
        Long diaId = criarDiaAtual().getId();
        Long venda = registrarId(diaId, venda("VENDA", "40.00", "IFOOD", "PIX", "Marmita"));
        Map<String, Object> antes = jdbc.queryForMap("SELECT * FROM lancamento WHERE id = ?", venda);

        ResponseEntity<Map> resposta = estornar(diaId, venda);

        assertEquals(200, resposta.getStatusCode().value());
        Map<String, Object> corpo = resposta.getBody();
        assertEquals(venda.longValue(), ((Number) corpo.get("id")).longValue());
        assertEquals(diaId.longValue(), ((Number) corpo.get("diaId")).longValue());
        assertEquals(true, corpo.get("estornado"));
        OffsetDateTime estornadoEm = OffsetDateTime.parse((String) corpo.get("estornadoEm"));
        assertEquals(-3 * 3600, estornadoEm.getOffset().getTotalSeconds());
        assertTrue(Duration.between(estornadoEm, OffsetDateTime.now(FUSO)).abs().getSeconds() <= 10);
        assertEquals("40.00", corpo.get("valor"));
        assertEquals("IFOOD", corpo.get("canal"));
        assertEquals("PIX", corpo.get("formaPagamento"));
        assertEquals("Marmita", corpo.get("descricao"));

        Map<String, Object> depois = jdbc.queryForMap("SELECT * FROM lancamento WHERE id = ?", venda);
        assertNotNull(depois.get("estornado_em"));
        for (String coluna : antes.keySet()) {
            if (!coluna.equals("estornado_em")) {
                assertEquals(antes.get(coluna), depois.get(coluna), coluna);
            }
        }
        assertEquals(1L, contarLancamentos(diaId));
    }

    @Test
    void estornaSaidaDaGavetaSaidaPorContaPixESangria() {
        Long diaId = criarDiaAtual().getId();
        Long gaveta = registrarId(diaId, saida("30.00", "PAGAMENTO_MOTOBOY", "GAVETA", null));
        Long contaPix = registrarId(diaId, saida("60.00", "COMPRA_INSUMOS", "CONTA_PIX", null));
        Long sangria = registrarId(diaId, saida("15.00", "SANGRIA", null, null));

        for (Long id : List.of(gaveta, contaPix, sangria)) {
            ResponseEntity<Map> resposta = estornar(diaId, id);
            assertEquals(200, resposta.getStatusCode().value());
            assertEquals(true, resposta.getBody().get("estornado"));
            assertEquals("SAIDA", resposta.getBody().get("tipo"));
        }
        assertEquals(3L, contarLancamentos(diaId));
        assertEquals(3L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM lancamento WHERE dia_id = ? AND estornado_em IS NOT NULL AND ativo = true",
                Long.class, diaId));
    }

    @Test
    void ignoraOCorpoEnviado() {
        Long diaId = criarDiaAtual().getId();
        Long venda = registrarId(diaId, vendaValida());
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        Map<String, Object> corpo = Map.of("valor", "1.00", "estornadoEm", "2020-01-01T00:00:00-03:00",
                "descricao", "Outra");

        ResponseEntity<Map> resposta = restTemplate.postForEntity(
                url("/api/v1/dias/" + diaId + "/lancamentos/" + venda + "/estorno"),
                new HttpEntity<>(corpo, cabecalhos), Map.class);

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals("32.50", resposta.getBody().get("valor"));
        assertEquals("Marmita grande", resposta.getBody().get("descricao"));
        assertTrue(((String) resposta.getBody().get("estornadoEm")).startsWith(
                LocalDate.now(FUSO).toString()));
    }

    @Test
    void aListagemDepoisDoEstornoTrazALinhaMarcada() {
        Long diaId = criarDiaAtual().getId();
        Long venda = registrarId(diaId, vendaValida());
        Long saida = registrarId(diaId, saidaValida());
        String estornadoEm = (String) estornar(diaId, venda).getBody().get("estornadoEm");

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> itens = (List<Map<String, Object>>) listar(diaId).getBody().get("itens");

        Map<String, Object> linhaVenda = itens.stream()
                .filter(item -> ((Number) item.get("id")).longValue() == venda).findFirst().orElseThrow();
        Map<String, Object> linhaSaida = itens.stream()
                .filter(item -> ((Number) item.get("id")).longValue() == saida).findFirst().orElseThrow();
        assertEquals(true, linhaVenda.get("estornado"));
        assertEquals(estornadoEm, linhaVenda.get("estornadoEm"));
        assertEquals(false, linhaSaida.get("estornado"));
        assertNull(linhaSaida.get("estornadoEm"));
    }

    @Test
    void oSegundoEstornoERecusadoSemMudarOMomento() {
        Long diaId = criarDiaAtual().getId();
        Long venda = registrarId(diaId, vendaValida());
        estornar(diaId, venda);
        String primeiro = estornadoEm(venda);

        ResponseEntity<Map> resposta = estornar(diaId, venda);

        assertEquals(422, resposta.getStatusCode().value());
        assertEquals("Esta movimentação já foi estornada.", resposta.getBody().get("mensagem"));
        assertEquals(primeiro, estornadoEm(venda));
    }

    @Test
    void diaEncerradoRecusaOEstornoMesmoComLancamentoInvalido() {
        DiaDTO dia = criarDiaAtual();
        Long venda = registrarId(dia.getId(), vendaValida());
        encerrar(dia.getId());
        List<Map<String, Object>> antes = linhas(dia.getId());

        for (String lancamentoId : List.of(venda.toString(), "abc", "999999")) {
            ResponseEntity<Map> resposta = estornar(dia.getId(), lancamentoId);
            assertEquals(422, resposta.getStatusCode().value(), lancamentoId);
            assertEquals(DIA_ENCERRADO, resposta.getBody().get("mensagem"), lancamentoId);
        }
        assertEquals(antes, linhas(dia.getId()));
        assertNull(estornadoEm(venda));
    }

    @ParameterizedTest
    @ValueSource(strings = {"999999", "abc", "+5", "-5", "99999999999999999999"})
    void lancamentoInvalidoOuInexistenteRespondeMovimentacaoNaoEncontrada(String lancamentoId) {
        Long diaId = criarDiaAtual().getId();
        registrarId(diaId, vendaValida());
        List<Map<String, Object>> antes = linhas(diaId);

        ResponseEntity<Map> resposta = estornar(diaId, lancamentoId);

        assertEquals(404, resposta.getStatusCode().value());
        assertEquals("Movimentação não encontrada.", resposta.getBody().get("mensagem"));
        assertEquals(antes, linhas(diaId));
    }

    @Test
    void lancamentoDeOutroDiaRespondeMovimentacaoNaoEncontrada() {
        DiaDTO primeiro = criarDiaAtual();
        Long doPrimeiro = registrarId(primeiro.getId(), vendaValida());
        encerrar(primeiro.getId());
        Long segundo = criarDiaAtual().getId();
        registrarId(segundo, vendaValida());

        ResponseEntity<Map> resposta = estornar(segundo, doPrimeiro);

        assertEquals(404, resposta.getStatusCode().value());
        assertEquals("Movimentação não encontrada.", resposta.getBody().get("mensagem"));
        assertNull(estornadoEm(doPrimeiro));
    }

    @ParameterizedTest
    @ValueSource(strings = {"999999", "abc"})
    void diaInvalidoOuInexistenteRespondeDiaNaoEncontrado(String diaId) {
        Long atual = criarDiaAtual().getId();
        Long venda = registrarId(atual, vendaValida());

        ResponseEntity<Map> resposta = estornar(diaId, venda);

        assertEquals(404, resposta.getStatusCode().value());
        assertEquals("Dia não encontrado.", resposta.getBody().get("mensagem"));
        assertNull(estornadoEm(venda));
    }

    @Test
    void aceitaZerosAEsquerdaNosDoisIdentificadores() {
        Long diaId = criarDiaAtual().getId();
        Long venda = registrarId(diaId, vendaValida());

        ResponseEntity<Map> resposta = estornar("00" + diaId, "00" + venda);

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(venda.longValue(), ((Number) resposta.getBody().get("id")).longValue());
        assertNotNull(estornadoEm(venda));
    }

    @Test
    void estornoDepoisDaMeiaNoiteGravaADataDoMomento() {
        DiaDTO dia = criarDiaAtual();
        Long venda = registrarId(dia.getId(), vendaValida());
        LocalDate ontem = LocalDate.now(FUSO).minusDays(1);
        jdbc.update("UPDATE dia SET data_inicio = ?, hora_inicio = '23:00:00' WHERE id = ?",
                Date.valueOf(ontem), dia.getId());

        ResponseEntity<Map> resposta = estornar(dia.getId(), venda);

        assertEquals(200, resposta.getStatusCode().value());
        OffsetDateTime estornadoEm = OffsetDateTime.parse((String) resposta.getBody().get("estornadoEm"));
        assertTrue(estornadoEm.toLocalDate().isAfter(ontem));
        assertEquals(LocalDate.now(FUSO), estornadoEm.toLocalDate());
    }
}
