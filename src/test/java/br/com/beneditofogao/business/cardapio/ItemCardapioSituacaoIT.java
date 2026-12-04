package br.com.beneditofogao.business.cardapio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

/** Inativar e reativar de ponta a ponta, cenário 10 do guia rápido. */
class ItemCardapioSituacaoIT extends ItemCardapioIntegrationTestBase {

    private ResponseEntity<ItemCardapioDTO> acao(Object id, String acao) {
        return restTemplate.exchange(url(BASE + "/" + id + "/" + acao), HttpMethod.PATCH, HttpEntity.EMPTY,
                ItemCardapioDTO.class);
    }

    @Test
    void inativarERepetirDevolvem200ComAtivoFalso() {
        Long id = inserir("Refrigerante lata", "6.00", true);

        var primeira = acao(id, "inativar");
        var segunda = acao(id, "inativar");

        assertEquals(200, primeira.getStatusCode().value());
        assertFalse(primeira.getBody().isAtivo());
        assertEquals(200, segunda.getStatusCode().value());
        assertFalse(segunda.getBody().isAtivo());
        assertEquals(false, linha(id).get("ativo"));
    }

    @Test
    void reativarERepetirDevolvem200ComAtivoVerdadeiro() {
        Long id = inserir("Refrigerante lata", "6.00", false);

        var primeira = acao(id, "reativar");
        var segunda = acao(id, "reativar");

        assertEquals(200, primeira.getStatusCode().value());
        assertTrue(primeira.getBody().isAtivo());
        assertEquals(200, segunda.getStatusCode().value());
        assertTrue(segunda.getBody().isAtivo());
        assertEquals(true, linha(id).get("ativo"));
    }

    @Test
    void itemInativoSaiDaRelacaoPadraoEFicaNaRelacaoComInativos() {
        Long id = inserir("Refrigerante lata", "6.00", true);

        acao(id, "inativar");

        assertTrue(ids("").stream().noneMatch(id::equals));
        assertTrue(ids("?inativos=true").contains(id));

        acao(id, "reativar");

        assertTrue(ids("").contains(id));
    }

    @Test
    void nomeEPrecoNaoMudam() {
        Long id = inserir("Refrigerante lata", "6.00", true);

        var inativado = acao(id, "inativar").getBody();
        var reativado = acao(id, "reativar").getBody();

        assertEquals("Refrigerante lata", inativado.getNome());
        assertEquals("6.00", inativado.getPreco());
        assertEquals("Refrigerante lata", reativado.getNome());
        assertEquals("6.00", reativado.getPreco());
        assertEquals(Map.of("nome", "Refrigerante lata", "preco", "6.00", "ativo", true), linha(id));
    }

    @Test
    void nomeDeItemInativoContinuaRecusadoComoRepetido() {
        Long id = inserir("Refrigerante lata", "6.00", true);
        acao(id, "inativar");

        assertRecusaCampo(criarComErro(corpo("REFRIGERANTE LATA", "6.00")), "[nome] Já existe um item com esse nome.");
        assertEquals(1, contarItens());
    }

    @Test
    void itemInexistenteOuIdForaDoFormatoRecebe404SemMudarNada() {
        inserir("Refrigerante lata", "6.00", true);
        List<Map<String, Object>> antes = fotografia();

        for (String id : new String[] {"999999", "abc"}) {
            for (String acao : new String[] {"inativar", "reativar"}) {
                assertNaoEncontrado(chamar(HttpMethod.PATCH, BASE + "/" + id + "/" + acao, null));
            }
        }
        assertEquals(antes, fotografia());
    }

    @Test
    void outrosMetodosNasRotasDeSituacaoNaoMudamNada() {
        Long id = inserir("Refrigerante lata", "6.00", true);
        List<Map<String, Object>> antes = fotografia();

        for (HttpMethod metodo : new HttpMethod[] {HttpMethod.GET, HttpMethod.POST, HttpMethod.DELETE}) {
            ResponseEntity<Map> resposta = chamar(metodo, BASE + "/" + id + "/inativar", null);
            assertFalse(resposta.getStatusCode().is2xxSuccessful(), metodo + " " + resposta);
        }
        assertFalse(chamar(HttpMethod.DELETE, BASE + "/" + id, null).getStatusCode().is2xxSuccessful());
        assertEquals(antes, fotografia());
    }

    private List<Long> ids(String consulta) {
        ItemCardapioDTO[] itens = restTemplate.getForEntity(url(BASE + consulta), ItemCardapioDTO[].class).getBody();
        return Arrays.stream(itens).map(ItemCardapioDTO::getId).toList();
    }
}
