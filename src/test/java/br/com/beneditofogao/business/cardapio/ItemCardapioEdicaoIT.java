package br.com.beneditofogao.business.cardapio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

/** Alteração de um item de ponta a ponta, cenários 7 e 8 do guia rápido. */
class ItemCardapioEdicaoIT extends ItemCardapioIntegrationTestBase {

    private ResponseEntity<ItemCardapioDTO> atualizar(Object id, Map<String, Object> corpo) {
        return restTemplate.exchange(url(BASE + "/" + id), HttpMethod.PUT, new HttpEntity<>(corpo),
                ItemCardapioDTO.class);
    }

    private ResponseEntity<Map> atualizarComErro(Object id, Map<String, Object> corpo) {
        return chamar(HttpMethod.PUT, BASE + "/" + id, corpo);
    }

    @Test
    void alteraNomeEPreco() {
        Long id = inserir("Suco natural", "8.00", true);

        var resposta = atualizar(id, corpo(" Suco de cupuaçu ", "9.5"));

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(id, resposta.getBody().getId());
        assertEquals("Suco de cupuaçu", resposta.getBody().getNome());
        assertEquals("9.50", resposta.getBody().getPreco());
        assertTrue(resposta.getBody().isAtivo());
        assertEquals(Map.of("nome", "Suco de cupuaçu", "preco", "9.50", "ativo", true), linha(id));
    }

    @Test
    void itemInativoContinuaInativoComOsValoresNovos() {
        Long id = inserir("Refrigerante lata", "6.00", false);

        var resposta = atualizar(id, corpo("Refrigerante 350 ml", "6.50"));

        assertEquals(200, resposta.getStatusCode().value());
        assertFalse(resposta.getBody().isAtivo());
        assertEquals(Map.of("nome", "Refrigerante 350 ml", "preco", "6.50", "ativo", false), linha(id));
    }

    @Test
    void ativoDoCorpoEIgnorado() {
        Long id = inserir("Marmita grande", "28.00", true);
        Map<String, Object> corpo = new LinkedHashMap<>(corpo("Marmita G", "30.00"));
        corpo.put("ativo", false);
        corpo.put("id", 999);

        var resposta = atualizar(id, corpo);

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(id, resposta.getBody().getId());
        assertTrue(resposta.getBody().isAtivo());
        assertEquals(true, linha(id).get("ativo"));
    }

    @Test
    void renomearSoTrocandoMaiusculasDoProprioNomeEAceito() {
        Long id = inserir("marmita grande", "28.00", true);

        var resposta = atualizar(id, corpo("Marmita grande", "28.00"));

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals("Marmita grande", linha(id).get("nome"));
    }

    @Test
    void nomeDeOutroItemERecusadoSemAlterar() {
        inserir("Marmita grande", "28.00", true);
        Long id = inserir("Suco natural", "8.00", true);
        List<Map<String, Object>> antes = fotografia();

        assertRecusaCampo(atualizarComErro(id, corpo("MARMITA grande", "8.00")),
                "[nome] Já existe um item com esse nome.");
        assertEquals(antes, fotografia());
    }

    @Test
    void recusasDeCampoDoContratoSemAlterar() {
        Long id = inserir("Suco natural", "8.00", true);
        List<Map<String, Object>> antes = fotografia();

        assertRecusaCampo(atualizarComErro(id, corpo("  ", "8.00")), "[nome] Informe o nome do item.");
        assertRecusaCampo(atualizarComErro(id, corpo("a".repeat(61), "8.00")),
                "[nome] O nome do item deve ter no máximo 60 caracteres.");
        assertRecusaCampo(atualizarComErro(id, corpo("Suco", "5,00")), "[preco] Informe um preço válido, em reais.");
        assertRecusaCampo(atualizarComErro(id, corpo("Suco", "10.555")), "[preco] Use no máximo duas casas decimais.");
        assertRecusaCampo(atualizarComErro(id, corpo("Suco", "0")), "[preco] Informe um preço maior que zero.");
        assertRecusaCampo(atualizarComErro(id, corpo("Suco", "100000.00")),
                "[preco] O preço deve ser de no máximo R$ 99.999,99.");
        assertRecusaCampo(chamar(HttpMethod.PUT, BASE + "/" + id, null), "[nome] Informe o nome do item.");
        assertEquals(antes, fotografia());
    }

    @Test
    void corpoInvalidoComIdInexistenteRecebe400() {
        assertRecusaCampo(atualizarComErro("999999", corpo("Suco", "0")), "[preco] Informe um preço maior que zero.");
        assertRecusaCampo(atualizarComErro("abc", corpo("", "8.00")), "[nome] Informe o nome do item.");
    }

    @Test
    void corpoValidoComItemInexistenteOuIdForaDoFormatoRecebe404() {
        inserir("Suco natural", "8.00", true);
        List<Map<String, Object>> antes = fotografia();

        for (String id : new String[] {"999999", "abc", "+7"}) {
            assertNaoEncontrado(atualizarComErro(id, corpo("Suco", "8.00")));
        }
        assertEquals(antes, fotografia());
    }

    @Test
    void zerosAEsquerdaAlteramOMesmoItem() {
        Long id = inserir("Bolo", "6.00", true);

        assertEquals(200, atualizar("00" + id, corpo("Bolo de milho", "7.00")).getStatusCode().value());
        assertEquals("Bolo de milho", linha(id).get("nome"));
    }
}
