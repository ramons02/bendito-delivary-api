package br.com.beneditofogao.business.cardapio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

/** Cadastro e leitura do cardápio de ponta a ponta, cenários 1, 2, 3 e 5 do guia rápido. */
class ItemCardapioControllerIT extends ItemCardapioIntegrationTestBase {

    @Test
    void cadastraComNomeAparadoPrecoEmTextoEAtivo() {
        var criado = criar("  Suco natural ", " 8 ");

        assertEquals(201, criado.getStatusCode().value());
        assertEquals("Suco natural", criado.getBody().getNome());
        assertEquals("8.00", criado.getBody().getPreco());
        assertTrue(criado.getBody().isAtivo());
        assertEquals(Map.of("nome", "Suco natural", "preco", "8.00", "ativo", true),
                linha(criado.getBody().getId()));
    }

    @Test
    void oPrecoSaiComoTextoNaRelacao() {
        criar("Marmita grande", "28.00");

        ResponseEntity<List> relacao = restTemplate.getForEntity(url(BASE), List.class);

        Map<?, ?> item = (Map<?, ?>) relacao.getBody().get(0);
        assertEquals("28.00", item.get("preco"));
        assertEquals(true, item.get("ativo"));
        assertEquals("Marmita grande", item.get("nome"));
    }

    @Test
    void idEAtivoDoCorpoSaoIgnorados() {
        Long existente = inserir("Outro item", "5.00", true);
        Map<String, Object> corpo = new LinkedHashMap<>(corpo("Bolo", "6.50"));
        corpo.put("id", existente);
        corpo.put("ativo", false);

        ResponseEntity<ItemCardapioDTO> criado = restTemplate.postForEntity(url(BASE), corpo, ItemCardapioDTO.class);

        assertEquals(201, criado.getStatusCode().value());
        assertTrue(criado.getBody().getId() > existente);
        assertTrue(criado.getBody().isAtivo());
        assertEquals("Outro item", linha(existente).get("nome"));
    }

    @Test
    void cardapioVazioEUmaListaVazia() {
        assertEquals("[]", restTemplate.getForEntity(url(BASE), String.class).getBody());
        assertEquals("[]", restTemplate.getForEntity(url(BASE + "?inativos=true"), String.class).getBody());
    }

    @Test
    void relacaoPadraoTrazSoOsAtivosEComInativosTrazTodosEmOrdemDeId() {
        Long ativo = inserir("Marmita", "20.00", true);
        Long inativo = inserir("Refrigerante lata", "6.00", false);
        Long outro = inserir("Bolo", "7.00", true);

        ItemCardapioDTO[] padrao = restTemplate.getForEntity(url(BASE), ItemCardapioDTO[].class).getBody();
        ItemCardapioDTO[] falso = restTemplate.getForEntity(url(BASE + "?inativos=false"), ItemCardapioDTO[].class)
                .getBody();
        ItemCardapioDTO[] todos = restTemplate.getForEntity(url(BASE + "?inativos=true"), ItemCardapioDTO[].class)
                .getBody();

        assertEquals(List.of(ativo, outro), ids(padrao));
        assertEquals(List.of(ativo, outro), ids(falso));
        assertEquals(List.of(ativo, inativo, outro), ids(todos));
        assertFalse(todos[1].isAtivo());
    }

    @Test
    void inativosComOutroValorERecusado() {
        ResponseEntity<Map> resposta = restTemplate.getForEntity(url(BASE + "?inativos=talvez"), Map.class);

        assertRecusaCampo(resposta, "[inativos] Informe true ou false.");
    }

    @Test
    void consultaTrazOItemAtivoOuInativoEAceitaZerosAEsquerda() {
        Long inativo = inserir("Refrigerante lata", "6.00", false);

        var resposta = restTemplate.getForEntity(url(BASE + "/00" + inativo), ItemCardapioDTO.class);

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(inativo, resposta.getBody().getId());
        assertEquals("6.00", resposta.getBody().getPreco());
        assertFalse(resposta.getBody().isAtivo());
    }

    @Test
    void consultaDeItemInexistenteOuForaDoFormatoRecebe404ComAMensagemFixa() {
        inserir("Marmita", "20.00", true);
        for (String id : new String[] {"999999", "abc", "+7", "-1", "7a", "99999999999999999999"}) {
            assertNaoEncontrado(restTemplate.getForEntity(url(BASE + "/" + id), Map.class));
        }
    }

    @Test
    void recusasDoNomeEmTextoFixoSemGravar() {
        String nome = "[nome] Informe o nome do item.";
        assertRecusaCampo(criarComErro(corpo(null, "10.00")), nome);
        assertRecusaCampo(criarComErro(corpo("", "10.00")), nome);
        assertRecusaCampo(criarComErro(corpo("   ", "10.00")), nome);
        assertRecusaCampo(criarComErro(corpo("a".repeat(61), "10.00")),
                "[nome] O nome do item deve ter no máximo 60 caracteres.");
        assertEquals(0, contarItens());
    }

    @Test
    void nomeDeSessentaCaracteresEAceito() {
        assertEquals(201, criar("a".repeat(60), "10.00").getStatusCode().value());
    }

    @Test
    void recusasDoPrecoEmTextoFixoSemGravar() {
        String invalido = "[preco] Informe um preço válido, em reais.";
        assertRecusaCampo(criarComErro(corpo("Suco", null)), invalido);
        for (String preco : new String[] {"abc", "1e3", "+5", "5,00"}) {
            assertRecusaCampo(criarComErro(corpo("Suco", preco)), invalido);
        }
        assertRecusaCampo(criarComErro(corpo("Suco", "10.555")), "[preco] Use no máximo duas casas decimais.");
        for (String preco : new String[] {"0", "0.00", "-5.00"}) {
            assertRecusaCampo(criarComErro(corpo("Suco", preco)), "[preco] Informe um preço maior que zero.");
        }
        assertRecusaCampo(criarComErro(corpo("Suco", "100000.00")),
                "[preco] O preço deve ser de no máximo R$ 99.999,99.");
        assertEquals(0, contarItens());
    }

    @Test
    void precoNoTetoEAceito() {
        assertEquals("99999.99", criar("Banquete", "99999.99").getBody().getPreco());
    }

    @Test
    void comNomeEPrecoInvalidosSoONomeERecusado() {
        assertRecusaCampo(criarComErro(corpo("", "abc")), "[nome] Informe o nome do item.");
    }

    @Test
    void semCorpoRecusaONome() {
        assertRecusaCampo(chamar(HttpMethod.POST, BASE, null), "[nome] Informe o nome do item.");
        assertEquals(0, contarItens());
    }

    @Test
    void nomeRepetidoSemDiferenciarMaiusculasERecusado() {
        criar("Marmita grande", "28.00");
        List<Map<String, Object>> antes = fotografia();

        assertRecusaCampo(criarComErro(corpo("MARMITA GRANDE", "30.00")), "[nome] Já existe um item com esse nome.");
        assertRecusaCampo(criarComErro(corpo("  marmita GRANDE ", "30.00")),
                "[nome] Já existe um item com esse nome.");
        assertEquals(antes, fotografia());
    }

    @Test
    void nomeDeItemInativoTambemContaComoRepetido() {
        inserir("Refrigerante lata", "6.00", false);

        assertRecusaCampo(criarComErro(corpo("refrigerante lata", "6.00")), "[nome] Já existe um item com esse nome.");
    }

    @Test
    void nomesQueDiferemSoNoAcentoSaoItensDiferentes() {
        assertEquals(201, criar("Água mineral", "4.00").getStatusCode().value());
        assertEquals(201, criar("Agua mineral", "4.00").getStatusCode().value());
        assertEquals(2, contarItens());
    }

    @Test
    void caminhoAntigoToggleStatusEExclusaoNaoExistem() {
        Long id = inserir("Marmita", "20.00", true);
        List<Map<String, Object>> antes = fotografia();

        List<ResponseEntity<Map>> respostas = List.of(
                chamar(HttpMethod.GET, "/api/itens-cardapio", null),
                chamar(HttpMethod.POST, "/api/itens-cardapio", corpo("Bolo", "5.00")),
                chamar(HttpMethod.PATCH, "/api/itens-cardapio/" + id + "/toggle-status", null),
                chamar(HttpMethod.PATCH, BASE + "/" + id + "/toggle-status", null),
                chamar(HttpMethod.DELETE, BASE + "/" + id, null),
                chamar(HttpMethod.DELETE, BASE, null));

        for (ResponseEntity<Map> resposta : respostas) {
            assertFalse(resposta.getStatusCode().is2xxSuccessful(), resposta.toString());
            assertFalse(resposta.getStatusCode().is5xxServerError(), resposta.toString());
        }
        assertEquals(antes, fotografia());
    }

    private static List<Long> ids(ItemCardapioDTO[] itens) {
        return Arrays.stream(itens).map(ItemCardapioDTO::getId).toList();
    }
}
