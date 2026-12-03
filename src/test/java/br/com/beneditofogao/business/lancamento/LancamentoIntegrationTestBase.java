package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.business.dia.DiaDTO;
import br.com.beneditofogao.business.dia.DiasEncerradosDTO;
import br.com.beneditofogao.business.dia.EncerramentoDiaDTO;
import br.com.beneditofogao.business.dia.FechamentoTesteApoio;
import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.ResponseEntity;

/**
 * Apoio das classes de integração do registro de venda. Cada teste começa e
 * termina com as tabelas vazias, para que a restrição de um único dia em
 * andamento não interfira no seguinte.
 */
abstract class LancamentoIntegrationTestBase extends AbstractIntegrationTest {

    protected static final String ATUAL = "/api/v1/dias/atual";
    protected static final String ENCERRAR = "/api/v1/dias/atual/encerrar";
    protected static final String ENCERRADOS = "/api/v1/dias/encerrados";

    @BeforeEach
    void limparAntesDoTeste() {
        limparTabelas();
    }

    @AfterEach
    void limparDepoisDoTeste() {
        limparTabelas();
    }

    protected void limparTabelas() {
        jdbc.execute("DELETE FROM lancamento");
        jdbc.execute("DELETE FROM dia");
    }

    protected DiaDTO criarDiaAtual() {
        return restTemplate.getForEntity(url(ATUAL), DiaDTO.class).getBody();
    }

    protected ResponseEntity<LancamentoDTO> registrar(Long diaId, Map<String, Object> corpo) {
        return restTemplate.postForEntity(url(lancamentos(diaId)), corpo, LancamentoDTO.class);
    }

    protected ResponseEntity<Map> registrarComErro(Long diaId, Map<String, Object> corpo) {
        return restTemplate.postForEntity(url(lancamentos(diaId)), corpo, Map.class);
    }

    protected ResponseEntity<Map> registrarComErro(String diaId, Map<String, Object> corpo) {
        return restTemplate.postForEntity(url("/api/v1/dias/" + diaId + "/lancamentos"), corpo, Map.class);
    }

    protected ResponseEntity<Map> registrarSemCorpo(Long diaId) {
        return restTemplate.postForEntity(url(lancamentos(diaId)), null, Map.class);
    }

    protected ResponseEntity<EncerramentoDiaDTO> encerrar(Long diaId) {
        // Conferência e confirmação da HU-008, com o corpo completo do encerramento.
        return FechamentoTesteApoio.encerrar(restTemplate, this::url, diaId.toString(),
                EncerramentoDiaDTO.class);
    }

    protected ResponseEntity<DiasEncerradosDTO> historico() {
        return restTemplate.getForEntity(url(ENCERRADOS), DiasEncerradosDTO.class);
    }

    protected Map<String, Object> vendaValida() {
        return venda("VENDA", "32.50", "WHATSAPP_BALCAO", "DINHEIRO", "Marmita grande");
    }

    protected Map<String, Object> venda(String tipo, String valor, String canal,
                                        String formaPagamento, String descricao) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        if (tipo != null) {
            corpo.put("tipo", tipo);
        }
        if (valor != null) {
            corpo.put("valor", valor);
        }
        if (canal != null) {
            corpo.put("canal", canal);
        }
        if (formaPagamento != null) {
            corpo.put("formaPagamento", formaPagamento);
        }
        if ("DINHEIRO".equals(formaPagamento) && valor != null) {
            // Desde a calculadora de troco, a venda em dinheiro exige o valor recebido.
            corpo.put("valorRecebido", valor);
        }
        if (descricao != null) {
            corpo.put("descricao", descricao);
        }
        return corpo;
    }

    protected Map<String, Object> saidaValida() {
        return saida("60.00", "PAGAMENTO_MOTOBOY", "CONTA_PIX", "Diária");
    }

    protected Map<String, Object> saida(String valor, String categoria, String origemRecurso,
                                        String descricao) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("tipo", "SAIDA");
        if (valor != null) {
            corpo.put("valor", valor);
        }
        if (categoria != null) {
            corpo.put("categoria", categoria);
        }
        if (origemRecurso != null) {
            corpo.put("origemRecurso", origemRecurso);
        }
        if (descricao != null) {
            corpo.put("descricao", descricao);
        }
        return corpo;
    }

    protected Map<String, Object> ultimoLancamento(Long diaId) {
        return jdbc.queryForMap("""
                SELECT tipo, valor::text AS valor, categoria, origem_recurso, descricao, origem,
                       canal, forma_pagamento, valor_recebido, troco
                  FROM lancamento WHERE dia_id = ? ORDER BY id DESC LIMIT 1
                """, diaId);
    }

    protected long contarLancamentos(Long diaId) {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM lancamento WHERE dia_id = ?", Long.class, diaId);
    }

    protected String valorDoUltimoLancamento(Long diaId) {
        return jdbc.queryForObject("""
                SELECT valor::text FROM lancamento
                 WHERE dia_id = ? ORDER BY id DESC LIMIT 1
                """, String.class, diaId);
    }

    protected String descricaoDoUltimoLancamento(Long diaId) {
        return jdbc.queryForObject("""
                SELECT descricao FROM lancamento
                 WHERE dia_id = ? ORDER BY id DESC LIMIT 1
                """, String.class, diaId);
    }

    /** Estorna uma movimentação, sem corpo. Aceita os identificadores como texto. */
    protected ResponseEntity<Map> estornar(Object diaId, Object lancamentoId) {
        return restTemplate.postForEntity(
                url("/api/v1/dias/" + diaId + "/lancamentos/" + lancamentoId + "/estorno"), null, Map.class);
    }

    protected ResponseEntity<Map> listar(Object diaId) {
        return restTemplate.getForEntity(url("/api/v1/dias/" + diaId + "/lancamentos"), Map.class);
    }

    protected String estornadoEm(Long lancamentoId) {
        return jdbc.queryForObject(
                "SELECT estornado_em::text FROM lancamento WHERE id = ?", String.class, lancamentoId);
    }

    private String lancamentos(Long diaId) {
        return "/api/v1/dias/" + diaId + "/lancamentos";
    }
}
