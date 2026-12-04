package br.com.beneditofogao.business.cardapio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Apoio dos testes de ponta a ponta do cardápio, com PostgreSQL real e a sessão de teste
 * da HU-013. Cada teste começa e termina com a tabela vazia.
 */
abstract class ItemCardapioIntegrationTestBase extends AbstractIntegrationTest {

    protected static final String BASE = "/api/v1/itens-cardapio";

    @BeforeEach
    void limparAntesDoTeste() {
        jdbc.execute("DELETE FROM item_cardapio");
    }

    @AfterEach
    void limparDepoisDoTeste() {
        jdbc.execute("DELETE FROM item_cardapio");
    }

    protected static Map<String, Object> corpo(String nome, String preco) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        if (nome != null) {
            corpo.put("nome", nome);
        }
        if (preco != null) {
            corpo.put("preco", preco);
        }
        return corpo;
    }

    protected ResponseEntity<ItemCardapioDTO> criar(String nome, String preco) {
        return restTemplate.postForEntity(url(BASE), corpo(nome, preco), ItemCardapioDTO.class);
    }

    protected ResponseEntity<Map> criarComErro(Object corpo) {
        return restTemplate.postForEntity(url(BASE), corpo, Map.class);
    }

    protected ResponseEntity<Map> chamar(HttpMethod metodo, String caminho, Object corpo) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return restTemplate.exchange(url(caminho), metodo, new HttpEntity<>(corpo, cabecalhos), Map.class);
    }

    /** Insere um item direto no banco e devolve o identificador. */
    protected Long inserir(String nome, String preco, boolean ativo) {
        return jdbc.queryForObject("""
                INSERT INTO item_cardapio (nome, preco, data_hora_criacao, ativo)
                VALUES (?, CAST(? AS NUMERIC), now(), ?)
                RETURNING id
                """, Long.class, nome, preco, ativo);
    }

    protected long contarItens() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM item_cardapio", Long.class);
    }

    /** Fotografia da tabela, para provar que uma recusa não mudou nada. */
    protected List<Map<String, Object>> fotografia() {
        return jdbc.queryForList("SELECT * FROM item_cardapio ORDER BY id");
    }

    protected Map<String, Object> linha(Long id) {
        return jdbc.queryForMap("SELECT nome, preco::text AS preco, ativo FROM item_cardapio WHERE id = ?", id);
    }

    protected static void assertRecusaCampo(ResponseEntity<Map> resposta, String esperado) {
        assertEquals(400, resposta.getStatusCode().value(), String.valueOf(resposta.getBody()));
        assertEquals(esperado, resposta.getBody().get("message"));
    }

    protected static void assertNaoEncontrado(ResponseEntity<Map> resposta) {
        assertEquals(404, resposta.getStatusCode().value(), String.valueOf(resposta.getBody()));
        assertEquals(MensagensCardapio.ITEM_NAO_ENCONTRADO, resposta.getBody().get("mensagem"));
    }
}
