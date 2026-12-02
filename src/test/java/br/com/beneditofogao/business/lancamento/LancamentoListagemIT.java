package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Ponta a ponta da listagem das movimentações do dia, com PostgreSQL real. Nenhuma
 * rota grava o estorno neste pedido, então a movimentação estornada é gravada
 * direto no banco.
 */
class LancamentoListagemIT extends LancamentoIntegrationTestBase {

    private ResponseEntity<Map> listar(String diaId) {
        return restTemplate.getForEntity(url("/api/v1/dias/" + diaId + "/lancamentos"), Map.class);
    }

    private Long registrarEm(Long diaId, Map<String, Object> corpo, String registradoEm) {
        Long id = registrar(diaId, corpo).getBody().getId();
        jdbc.update("UPDATE lancamento SET registrado_em = ?::timestamptz WHERE id = ?", registradoEm, id);
        return id;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> itens(ResponseEntity<Map> resposta) {
        return (List<Map<String, Object>>) resposta.getBody().get("itens");
    }

    private static List<Long> ids(ResponseEntity<Map> resposta) {
        return itens(resposta).stream().map(item -> ((Number) item.get("id")).longValue()).toList();
    }

    @Test
    void listaTodasAsMovimentacoesDoDiaComOsCamposDoContrato() {
        Long diaId = criarDiaAtual().getId();
        Map<String, Object> dinheiro = venda("VENDA", "32.50", "WHATSAPP_BALCAO", "DINHEIRO", "Marmita grande");
        dinheiro.put("valorRecebido", "50.00");
        Long vendaDinheiro = registrarEm(diaId, dinheiro, "2026-12-01T11:02:09-03:00");
        Long vendaTrocoZero = registrarEm(diaId,
                venda("VENDA", "20.00", "TELEFONE", "DINHEIRO", null), "2026-12-01T11:20:00-03:00");
        Long vendaPix = registrarEm(diaId,
                venda("VENDA", "40.00", "IFOOD", "PIX", null), "2026-12-01T11:40:02-03:00");
        Long saida = registrarEm(diaId,
                saida("30.00", "PAGAMENTO_MOTOBOY", "GAVETA", null), "2026-12-01T12:10:44-03:00");
        Long sangria = registrarEm(diaId,
                saida("15.00", "SANGRIA", null, null), "2026-12-01T12:30:00-03:00");
        jdbc.update("UPDATE lancamento SET estornado_em = '2026-12-01T12:41:17-03:00'::timestamptz WHERE id = ?",
                vendaPix);

        ResponseEntity<Map> resposta = listar(diaId.toString());

        assertEquals(HttpStatus.OK, resposta.getStatusCode());
        assertEquals(diaId.longValue(), ((Number) resposta.getBody().get("diaId")).longValue());
        assertTrue(resposta.getBody().get("diaId") instanceof Number);
        assertEquals("EM_ANDAMENTO", resposta.getBody().get("estado"));
        assertEquals(List.of(sangria, saida, vendaPix, vendaTrocoZero, vendaDinheiro), ids(resposta));

        List<Map<String, Object>> itens = itens(resposta);
        for (Map<String, Object> item : itens) {
            assertEquals(List.of("id", "ativo", "diaId", "tipo", "valor", "canal", "formaPagamento",
                    "valorRecebido", "troco", "categoria", "origemRecurso", "descricao", "origem",
                    "registradoEm", "estornado", "estornadoEm").stream().sorted().toList(),
                    item.keySet().stream().sorted().toList());
        }

        Map<String, Object> itemSangria = itens.get(0);
        assertEquals("SAIDA", itemSangria.get("tipo"));
        assertEquals("15.00", itemSangria.get("valor"));
        assertEquals("SANGRIA", itemSangria.get("categoria"));
        assertEquals("GAVETA", itemSangria.get("origemRecurso"));
        assertEquals(false, itemSangria.get("estornado"));
        assertNull(itemSangria.get("estornadoEm"));

        Map<String, Object> itemSaida = itens.get(1);
        assertEquals("PAGAMENTO_MOTOBOY", itemSaida.get("categoria"));
        assertNull(itemSaida.get("canal"));
        assertNull(itemSaida.get("formaPagamento"));
        assertNull(itemSaida.get("valorRecebido"));
        assertNull(itemSaida.get("troco"));

        Map<String, Object> itemPix = itens.get(2);
        assertEquals("IFOOD", itemPix.get("canal"));
        assertEquals("PIX", itemPix.get("formaPagamento"));
        assertNull(itemPix.get("valorRecebido"));
        assertNull(itemPix.get("troco"));
        assertEquals(true, itemPix.get("estornado"));
        assertEquals("2026-12-01T12:41:17-03:00", itemPix.get("estornadoEm"));
        assertEquals("2026-12-01T11:40:02-03:00", itemPix.get("registradoEm"));

        Map<String, Object> itemTrocoZero = itens.get(3);
        assertEquals("20.00", itemTrocoZero.get("valorRecebido"));
        assertEquals("0.00", itemTrocoZero.get("troco"));
        assertNull(itemTrocoZero.get("descricao"));

        Map<String, Object> itemDinheiro = itens.get(4);
        assertEquals("VENDA", itemDinheiro.get("tipo"));
        assertEquals("32.50", itemDinheiro.get("valor"));
        assertEquals("WHATSAPP_BALCAO", itemDinheiro.get("canal"));
        assertEquals("DINHEIRO", itemDinheiro.get("formaPagamento"));
        assertEquals("50.00", itemDinheiro.get("valorRecebido"));
        assertEquals("17.50", itemDinheiro.get("troco"));
        assertEquals("Marmita grande", itemDinheiro.get("descricao"));
        assertEquals("MANUAL", itemDinheiro.get("origem"));
        assertEquals(diaId.longValue(), ((Number) itemDinheiro.get("diaId")).longValue());
        assertEquals(false, itemDinheiro.get("estornado"));
        assertNull(itemDinheiro.get("estornadoEm"));
    }

    @Test
    void desempataPeloIdDecrescenteNoMesmoInstante() {
        Long diaId = criarDiaAtual().getId();
        Long primeiro = registrarEm(diaId, venda("VENDA", "10.00", "IFOOD", "PIX", null),
                "2026-12-01T11:00:00-03:00");
        Long segundo = registrarEm(diaId, venda("VENDA", "11.00", "IFOOD", "PIX", null),
                "2026-12-01T11:00:00-03:00");

        assertEquals(List.of(segundo, primeiro), ids(listar(diaId.toString())));
    }

    @Test
    void diaSemLancamentosDevolveItensVazio() {
        Long diaId = criarDiaAtual().getId();

        ResponseEntity<Map> resposta = listar(diaId.toString());

        assertEquals(HttpStatus.OK, resposta.getStatusCode());
        assertTrue(itens(resposta).isEmpty());
    }

    @Test
    void naoTrazLancamentosDeOutroDiaEListaODiaEncerrado() {
        DiaDTO primeiro = criarDiaAtual();
        Long doPrimeiro = registrar(primeiro.getId(), vendaValida()).getBody().getId();
        encerrar(primeiro.getId());
        DiaDTO segundo = criarDiaAtual();
        Long doSegundo = registrar(segundo.getId(), saidaValida()).getBody().getId();

        ResponseEntity<Map> encerrado = listar(primeiro.getId().toString());
        ResponseEntity<Map> atual = listar(segundo.getId().toString());

        assertEquals("ENCERRADO", encerrado.getBody().get("estado"));
        assertEquals(List.of(doPrimeiro), ids(encerrado));
        assertEquals("EM_ANDAMENTO", atual.getBody().get("estado"));
        assertEquals(List.of(doSegundo), ids(atual));
    }

    @Test
    void zerosAEsquerdaListamOMesmoDia() {
        Long diaId = criarDiaAtual().getId();
        registrar(diaId, vendaValida());

        ResponseEntity<Map> resposta = listar("000" + diaId);

        assertEquals(HttpStatus.OK, resposta.getStatusCode());
        assertEquals(diaId.longValue(), ((Number) resposta.getBody().get("diaId")).longValue());
        assertEquals(1, itens(resposta).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"999999", "abc", "atual", "+17", "-1", "99999999999999999999"})
    void identificadorInvalidoOuInexistenteRespondeDiaNaoEncontrado(String diaId) {
        criarDiaAtual();

        ResponseEntity<Map> resposta = listar(diaId);

        assertEquals(HttpStatus.NOT_FOUND, resposta.getStatusCode());
        assertEquals("Dia não encontrado.", resposta.getBody().get("mensagem"));
    }

    @Test
    void aListagemNaoAlteraDiaNemLancamento() {
        Long diaId = criarDiaAtual().getId();
        registrar(diaId, vendaValida());
        registrar(diaId, saidaValida());
        List<Map<String, Object>> diasAntes = jdbc.queryForList("SELECT * FROM dia ORDER BY id");
        List<Map<String, Object>> lancamentosAntes = jdbc.queryForList("SELECT * FROM lancamento ORDER BY id");

        listar(diaId.toString());
        listar("999999");
        listar("abc");

        assertEquals(diasAntes, jdbc.queryForList("SELECT * FROM dia ORDER BY id"));
        assertEquals(lancamentosAntes, jdbc.queryForList("SELECT * FROM lancamento ORDER BY id"));
    }

    @Test
    void aColunaDoEstornoNasceNulaNosLancamentos() {
        Long diaId = criarDiaAtual().getId();
        registrar(diaId, vendaValida());
        registrar(diaId, saidaValida());

        Long estornados = jdbc.queryForObject(
                "SELECT COUNT(*) FROM lancamento WHERE estornado_em IS NOT NULL", Long.class);
        String tipo = jdbc.queryForObject("""
                SELECT data_type FROM information_schema.columns
                 WHERE table_name = 'lancamento' AND column_name = 'estornado_em'
                """, String.class);
        String nulavel = jdbc.queryForObject("""
                SELECT is_nullable FROM information_schema.columns
                 WHERE table_name = 'lancamento' AND column_name = 'estornado_em'
                """, String.class);

        assertEquals(0L, estornados);
        assertEquals("timestamp with time zone", tipo);
        assertEquals("YES", nulavel);
    }

    @Test
    void oRegistroDevolveONovoLancamentoComoNaoEstornado() {
        Long diaId = criarDiaAtual().getId();

        LancamentoDTO venda = registrar(diaId, vendaValida()).getBody();

        assertFalse(venda.isEstornado());
        assertNull(venda.getEstornadoEm());
        assertTrue(OffsetDateTime.parse(venda.getRegistradoEm()).getOffset() != null);
    }
}
