package br.com.beneditofogao.business.cardapio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.cardapio.ItemCardapioController.ItemCardapioRequest;
import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.math.BigDecimal;
import java.util.Arrays;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

class ItemCardapioControllerIT extends AbstractIntegrationTest {

    private static final String BASE = "/api/itens-cardapio";

    @AfterEach
    void limparTabela() {
        jdbc.execute("DELETE FROM item_cardapio");
    }

    @Test
    void criaEBuscaPorId() {
        var criado = restTemplate.postForEntity(url(BASE), new ItemCardapioRequest("Marmita grande", new BigDecimal("28.00")), ItemCardapioDTO.class);
        assertEquals(HttpStatus.CREATED, criado.getStatusCode());
        assertTrue(criado.getBody().isAtivo());

        var buscado = restTemplate.getForEntity(url(BASE + "/" + criado.getBody().getId()), ItemCardapioDTO.class);
        assertEquals(HttpStatus.OK, buscado.getStatusCode());
        assertEquals("Marmita grande", buscado.getBody().getNome());
        assertEquals(0, new BigDecimal("28.00").compareTo(buscado.getBody().getPreco()));
    }

    @Test
    void buscarInexistenteRetorna404() {
        var resp = restTemplate.getForEntity(url(BASE + "/999999"), String.class);
        assertEquals(HttpStatus.NOT_FOUND, resp.getStatusCode());
    }

    @Test
    void nomeVazioOuPrecoInvalidoRetorna422() {
        var semNome = restTemplate.postForEntity(url(BASE), new ItemCardapioRequest(" ", BigDecimal.TEN), String.class);
        assertEquals(422, semNome.getStatusCode().value());

        var precoZero = restTemplate.postForEntity(url(BASE), new ItemCardapioRequest("Suco", BigDecimal.ZERO), String.class);
        assertEquals(422, precoZero.getStatusCode().value());
    }

    @Test
    void nomeDuplicadoSemDiferenciarMaiusculasRetorna422() {
        restTemplate.postForEntity(url(BASE), new ItemCardapioRequest("Suco natural", new BigDecimal("8.00")), ItemCardapioDTO.class);
        var segunda = restTemplate.postForEntity(url(BASE), new ItemCardapioRequest("SUCO NATURAL", new BigDecimal("9.00")), String.class);
        assertEquals(422, segunda.getStatusCode().value());
    }

    @Test
    void atualizaNomeEPreco() {
        var criado = restTemplate.postForEntity(url(BASE), new ItemCardapioRequest("Marmita", new BigDecimal("20.00")), ItemCardapioDTO.class).getBody();

        var resp = restTemplate.exchange(url(BASE + "/" + criado.getId()), HttpMethod.PUT,
                new HttpEntity<>(new ItemCardapioRequest("Marmita média", new BigDecimal("22.00"))), ItemCardapioDTO.class);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertEquals("Marmita média", resp.getBody().getNome());
        assertEquals(0, new BigDecimal("22.00").compareTo(resp.getBody().getPreco()));
    }

    @Test
    void atualizarInexistenteRetorna404() {
        var resp = restTemplate.exchange(url(BASE + "/999999"), HttpMethod.PUT,
                new HttpEntity<>(new ItemCardapioRequest("Qualquer", BigDecimal.ONE)), String.class);
        assertEquals(HttpStatus.NOT_FOUND, resp.getStatusCode());
    }

    @Test
    void inativarTiraDaListagemPadraoMasMantemComInativos() {
        var criado = restTemplate.postForEntity(url(BASE), new ItemCardapioRequest("Sobremesa do dia", new BigDecimal("7.00")), ItemCardapioDTO.class).getBody();
        Long id = criado.getId();

        restTemplate.patchForObject(url(BASE + "/" + id + "/toggle-status"), null, Void.class);

        var ativos = restTemplate.getForEntity(url(BASE), ItemCardapioDTO[].class).getBody();
        assertTrue(Arrays.stream(ativos).noneMatch(i -> i.getId().equals(id)));

        var todos = restTemplate.getForEntity(url(BASE + "?inativos=true"), ItemCardapioDTO[].class).getBody();
        var inativo = Arrays.stream(todos).filter(i -> i.getId().equals(id)).findFirst().orElseThrow();
        assertFalse(inativo.isAtivo());

        restTemplate.patchForObject(url(BASE + "/" + id + "/toggle-status"), null, Void.class);
        var reativado = restTemplate.getForEntity(url(BASE + "/" + id), ItemCardapioDTO.class).getBody();
        assertTrue(reativado.isAtivo());
    }
}
