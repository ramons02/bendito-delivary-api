package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Apoio das classes de integração da transição do dia. Cada teste começa e termina
 * com as tabelas vazias, para que a restrição de um único dia em andamento não
 * interfira no seguinte.
 */
abstract class DiaIntegrationTestBase extends AbstractIntegrationTest {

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
        ResponseEntity<DiaDTO> resposta = restTemplate.getForEntity(url(ATUAL), DiaDTO.class);
        return resposta.getBody();
    }

    protected Long lancar(Long diaId, String tipo, String valor) {
        if ("VENDA".equals(tipo)) {
            return jdbc.queryForObject("""
                    INSERT INTO lancamento
                        (dia_id, tipo, valor, canal, forma_pagamento, origem,
                         registrado_em, data_hora_criacao, valor_recebido, troco, ativo)
                    VALUES (?, ?, ?::numeric, 'WHATSAPP_BALCAO', 'DINHEIRO', 'MANUAL',
                            now(), now(), ?::numeric, 0, true)
                    RETURNING id
                    """, Long.class, diaId, tipo, valor, valor);
        }
        return jdbc.queryForObject("""
                INSERT INTO lancamento (dia_id, tipo, valor, origem, registrado_em,
                                        data_hora_criacao, categoria, origem_recurso, ativo)
                VALUES (?, ?, ?::numeric, 'MANUAL', now(), now(), 'OUTRAS_DESPESAS', 'GAVETA', true)
                RETURNING id
                """, Long.class, diaId, tipo, valor);
    }

    /** Saída com categoria e origem do recurso, inserida direto no banco. */
    protected Long lancarSaida(Long diaId, String valor, String categoria, String origemRecurso) {
        return jdbc.queryForObject("""
                INSERT INTO lancamento (dia_id, tipo, valor, origem, registrado_em,
                                        data_hora_criacao, categoria, origem_recurso, ativo)
                VALUES (?, 'SAIDA', ?::numeric, 'MANUAL', now(), now(), ?, ?, true)
                RETURNING id
                """, Long.class, diaId, valor, categoria, origemRecurso);
    }

    protected ResponseEntity<EncerramentoDiaDTO> encerrar(String diaId) {
        return restTemplate.postForEntity(url(ENCERRAR), corpoComDiaId(diaId),
                EncerramentoDiaDTO.class);
    }

    protected ResponseEntity<Map> encerrarComErro(String diaId) {
        return restTemplate.postForEntity(url(ENCERRAR), corpoComDiaId(diaId), Map.class);
    }

    protected ResponseEntity<Map> encerrarSemCorpo() {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return restTemplate.postForEntity(url(ENCERRAR),
                new HttpEntity<>(null, cabecalhos), Map.class);
    }

    protected ResponseEntity<DiasEncerradosDTO> historico() {
        return restTemplate.getForEntity(url(ENCERRADOS), DiasEncerradosDTO.class);
    }

    protected long contarDias() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM dia", Long.class);
    }

    protected long contarDiasEmAndamento() {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM dia WHERE estado = 'EM_ANDAMENTO'", Long.class);
    }

    protected String estadoDoDia(Long id) {
        return jdbc.queryForObject("SELECT estado FROM dia WHERE id = ?", String.class, id);
    }

    protected String encerradoEmDoDia(Long id) {
        return jdbc.queryForObject(
                "SELECT encerrado_em::text FROM dia WHERE id = ?", String.class, id);
    }

    protected ResponseEntity<ResumoDiaDTO> resumo(Object diaId) {
        return restTemplate.getForEntity(url("/api/v1/dias/" + diaId + "/resumo"), ResumoDiaDTO.class);
    }

    protected ResponseEntity<Map> resumoComErro(String diaId) {
        return restTemplate.getForEntity(url("/api/v1/dias/" + diaId + "/resumo"), Map.class);
    }

    /** Registra uma venda pela rota da HU-003, com o valor recebido igual ao valor quando em dinheiro. */
    protected ResponseEntity<Map> registrarVenda(Long diaId, String valor, String formaPagamento) {
        return registrarVenda(diaId, valor, formaPagamento, "DINHEIRO".equals(formaPagamento) ? valor : null);
    }

    protected ResponseEntity<Map> registrarVenda(Long diaId, String valor, String formaPagamento,
                                                 String valorRecebido) {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("tipo", "VENDA");
        corpo.put("valor", valor);
        corpo.put("canal", "WHATSAPP_BALCAO");
        corpo.put("formaPagamento", formaPagamento);
        if (valorRecebido != null) {
            corpo.put("valorRecebido", valorRecebido);
        }
        return restTemplate.postForEntity(url("/api/v1/dias/" + diaId + "/lancamentos"), corpo, Map.class);
    }

    /** Registra uma saída pela rota da HU-005. */
    protected ResponseEntity<Map> registrarSaida(Long diaId, String valor, String categoria,
                                                 String origemRecurso) {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("tipo", "SAIDA");
        corpo.put("valor", valor);
        corpo.put("categoria", categoria);
        if (origemRecurso != null) {
            corpo.put("origemRecurso", origemRecurso);
        }
        return restTemplate.postForEntity(url("/api/v1/dias/" + diaId + "/lancamentos"), corpo, Map.class);
    }

    /** Estorna uma movimentação pela rota da HU-007, sem corpo. */
    protected ResponseEntity<Map> estornar(Object diaId, Object lancamentoId) {
        return restTemplate.postForEntity(
                url("/api/v1/dias/" + diaId + "/lancamentos/" + lancamentoId + "/estorno"), null, Map.class);
    }

    protected static Long idDe(ResponseEntity<Map> resposta) {
        return ((Number) resposta.getBody().get("id")).longValue();
    }

    private HttpEntity<Map<String, String>> corpoComDiaId(String diaId) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(Map.of("diaId", diaId), cabecalhos);
    }
}
