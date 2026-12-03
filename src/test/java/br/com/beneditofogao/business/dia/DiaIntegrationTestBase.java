package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.util.HashMap;
import java.util.List;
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

    /** Encerra pela conferência e confirmação da HU-008 (FechamentoTesteApoio). */
    protected ResponseEntity<EncerramentoDiaDTO> encerrar(String diaId) {
        return FechamentoTesteApoio.encerrar(restTemplate, this::url, diaId, EncerramentoDiaDTO.class);
    }

    protected ResponseEntity<Map> encerrarComErro(String diaId) {
        return FechamentoTesteApoio.encerrar(restTemplate, this::url, diaId, Map.class);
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

    /**
     * Dia encerrado inserido direto no banco, para datas passadas. Com {@code diferenca}
     * nula o dia fica sem conferência (dado anterior à HU-008); com ela, o esperado é
     * 100.00 e o contado, 100.00 mais a diferença.
     */
    protected Long inserirDiaEncerrado(String dataInicio, String horaInicio, String encerradoEm,
                                       String diferenca) {
        if (diferenca == null) {
            return jdbc.queryForObject("""
                    INSERT INTO dia (data_inicio, hora_inicio, estado, encerrado_em, data_hora_criacao, ativo)
                    VALUES (?::date, ?::time, 'ENCERRADO', ?::timestamptz, now(), true)
                    RETURNING id
                    """, Long.class, dataInicio, horaInicio, encerradoEm);
        }
        return jdbc.queryForObject("""
                INSERT INTO dia (data_inicio, hora_inicio, estado, encerrado_em, data_hora_criacao, ativo,
                                 troco_inicial, valor_esperado, valor_contado, diferenca)
                VALUES (?::date, ?::time, 'ENCERRADO', ?::timestamptz, now(), true,
                        0, 100.00, 100.00 + ?::numeric, ?::numeric)
                RETURNING id
                """, Long.class, dataInicio, horaInicio, encerradoEm, diferenca, diferenca);
    }

    /** Venda em dinheiro ou saída da categoria informada, inserida direto no banco. */
    protected Long lancarNoDia(Long diaId, String tipo, String valor, String categoria) {
        if ("VENDA".equals(tipo)) {
            return lancar(diaId, tipo, valor);
        }
        return lancarSaida(diaId, valor, categoria, "GAVETA");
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

    /** Conferência do caixa (HU-008) com o corpo informado, sem nulos no JSON. */
    protected ResponseEntity<Map> conferir(Map<String, String> corpo) {
        return restTemplate.postForEntity(url(FechamentoTesteApoio.CONFERIR),
                FechamentoTesteApoio.json(corpo), Map.class);
    }

    /** Encerramento com o corpo informado, sem passar pela conferência. */
    protected ResponseEntity<Map> encerrarCom(Map<String, String> corpo) {
        return restTemplate.postForEntity(url(ENCERRAR), FechamentoTesteApoio.json(corpo), Map.class);
    }

    /** Monta o corpo a partir de pares chave e valor, deixando fora os nulos. */
    protected static Map<String, String> corpo(String... paresChaveValor) {
        Map<String, String> mapa = new HashMap<>();
        for (int i = 0; i < paresChaveValor.length; i += 2) {
            mapa.put(paresChaveValor[i], paresChaveValor[i + 1]);
        }
        return mapa;
    }

    /** Os quatro valores de conferência gravados no dia, como texto, na ordem troco, esperado, contado, diferença. */
    protected List<String> valoresConferenciaDoDia(Long id) {
        return jdbc.queryForObject("""
                SELECT troco_inicial::text, valor_esperado::text, valor_contado::text, diferenca::text
                FROM dia WHERE id = ?
                """, (rs, n) -> java.util.Arrays.asList(rs.getString(1), rs.getString(2),
                rs.getString(3), rs.getString(4)), id);
    }

    /**
     * Dia do exemplo da HU-006 com dinheiro em gaveta de 55.00: venda em dinheiro de
     * 100.00, venda por PIX de 30.00 e saída da gaveta de 45.00.
     */
    protected DiaDTO diaDoExemplo() {
        DiaDTO dia = criarDiaAtual();
        registrarVenda(dia.getId(), "100.00", "DINHEIRO");
        registrarVenda(dia.getId(), "30.00", "PIX");
        registrarSaida(dia.getId(), "45.00", "COMPRA_INSUMOS", "GAVETA");
        return dia;
    }

    /** Detalhe do dia encerrado (HU-010). */
    protected ResponseEntity<DetalheDiaDTO> detalhe(Object diaId) {
        return restTemplate.getForEntity(url("/api/v1/dias/" + diaId + "/detalhe"), DetalheDiaDTO.class);
    }

    /** Detalhe lido como mapa, para conferir o JSON cru e as respostas de erro. */
    protected ResponseEntity<Map> detalheComoMapa(Object diaId) {
        return restTemplate.getForEntity(url("/api/v1/dias/" + diaId + "/detalhe"), Map.class);
    }

    /**
     * Confere o caixa com o contado e o troco informados (troco nulo fica em branco)
     * e encerra com o esperado devolvido, como a tela da HU-008.
     */
    protected String encerrarConferindo(Long diaId, String contado, String troco) {
        String id = diaId.toString();
        Map<String, String> conferencia = corpo("diaId", id, "valorContado", contado);
        if (troco != null) {
            conferencia.put("trocoInicial", troco);
        }
        ResponseEntity<Map> resposta = conferir(conferencia);
        assertEquals(200, resposta.getStatusCode().value());
        String esperado = (String) resposta.getBody().get("valorEsperado");
        Map<String, String> encerramento = new HashMap<>(conferencia);
        encerramento.put("valorEsperado", esperado);
        assertEquals(200, encerrarCom(encerramento).getStatusCode().value());
        return esperado;
    }

    protected static Long idDe(ResponseEntity<Map> resposta) {
        return ((Number) resposta.getBody().get("id")).longValue();
    }
}
