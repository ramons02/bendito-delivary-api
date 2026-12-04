package br.com.beneditofogao.business.sessao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cenário 11 do guia rápido: todas as rotas da tabela do plano da HU-013 (specs 001 a
 * 011), as do cardápio (spec 014), as do pedido (specs 015, 016 e 017), as das contas e as de
 * escrita da marca (spec 024) recusam com {@code 401} sem sessão válida, antes de qualquer
 * outra verificação e sem ler nem gravar nada. Rota nova de outra spec acrescenta a
 * linha em {@link #rotas()}. A leitura da marca e a logo são as únicas rotas de dados abertas
 * (Artigo VI, emenda 1.5.0) e ficam fora da lista, com um teste próprio. Com sessão, o
 * {@code PUT} da marca vai com corpo vazio ({@code 400}, sem gravar) e a restauração só grava o
 * padrão, o estado esperado pelos demais testes.
 */
class RotasProtegidasIT extends AbstractIntegrationTest {

    private static final String NAO_AUTENTICADO = "Faça o login para continuar.";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    /**
     * Rota com o método, o caminho (com {@code {dia}}, {@code {lancamento}}, {@code {item}} e
     * {@code {pedido}}) e o corpo.
     */
    record Rota(HttpMethod metodo, String caminho, String corpo) {
        @Override
        public String toString() {
            return metodo + " " + caminho;
        }
    }

    static Stream<Rota> rotas() {
        String venda = "{\"tipo\":\"VENDA\",\"valor\":\"10.00\",\"canal\":\"WHATSAPP_BALCAO\","
                + "\"formaPagamento\":\"PIX\"}";
        String fechamento = "{\"diaId\":\"{dia}\",\"valorContado\":\"0\",\"valorEsperado\":\"0.00\"}";
        String item = "{\"nome\":\"Marmita protegida\",\"preco\":\"20.00\"}";
        String pedido = "{\"cliente\":\"Maria\",\"canal\":\"IFOOD\",\"formaPagamento\":\"PIX\","
                + "\"total\":\"25.00\",\"itens\":[{\"itemCardapioId\":\"{item}\",\"quantidade\":1}]}";
        return Stream.of(
                new Rota(HttpMethod.GET, "/api/v1/dias/atual", null),
                new Rota(HttpMethod.POST, "/api/v1/dias/atual/encerrar", fechamento),
                new Rota(HttpMethod.GET, "/api/v1/dias/encerrados", null),
                new Rota(HttpMethod.POST, "/api/v1/dias/{dia}/lancamentos", venda),
                new Rota(HttpMethod.GET, "/api/v1/dias/atual/resumo", null),
                new Rota(HttpMethod.GET, "/api/v1/dias/{dia}/resumo", null),
                new Rota(HttpMethod.GET, "/api/v1/dias/{dia}/lancamentos", null),
                new Rota(HttpMethod.POST, "/api/v1/dias/{dia}/lancamentos/{lancamento}/estorno", null),
                new Rota(HttpMethod.POST, "/api/v1/dias/atual/conferir", fechamento),
                new Rota(HttpMethod.GET, "/api/v1/dias/atual/detalhe", null),
                new Rota(HttpMethod.GET, "/api/v1/dias/{dia}/detalhe", null),
                new Rota(HttpMethod.GET, "/api/v1/dias/encerrados/exportacao", null),
                new Rota(HttpMethod.GET, "/api/v1/dias/{dia}/exportacao", null),
                new Rota(HttpMethod.GET, "/api/v1/itens-cardapio", null),
                new Rota(HttpMethod.GET, "/api/v1/itens-cardapio?inativos=true", null),
                new Rota(HttpMethod.GET, "/api/v1/itens-cardapio/{item}", null),
                new Rota(HttpMethod.POST, "/api/v1/itens-cardapio", item),
                new Rota(HttpMethod.PUT, "/api/v1/itens-cardapio/{item}", item),
                new Rota(HttpMethod.PATCH, "/api/v1/itens-cardapio/{item}/inativar", null),
                new Rota(HttpMethod.PATCH, "/api/v1/itens-cardapio/{item}/reativar", null),
                new Rota(HttpMethod.POST, "/api/v1/dias/{dia}/pedidos", pedido),
                new Rota(HttpMethod.GET, "/api/v1/dias/{dia}/pedidos/{pedido}", null),
                new Rota(HttpMethod.GET, "/api/v1/dias/{dia}/pedidos", null),
                new Rota(HttpMethod.POST, "/api/v1/dias/{dia}/pedidos/{pedido}/cancelamento", null),
                new Rota(HttpMethod.GET, "/api/v1/dias/{dia}/itens-vendidos", null),
                new Rota(HttpMethod.GET, "/api/v1/contas", null),
                new Rota(HttpMethod.POST, "/api/v1/contas", "{}"),
                new Rota(HttpMethod.PUT, "/api/v1/contas/999999/senha", "{}"),
                new Rota(HttpMethod.POST, "/api/v1/contas/999999/desativacao", null),
                new Rota(HttpMethod.POST, "/api/v1/contas/999999/reativacao", null),
                new Rota(HttpMethod.PUT, "/api/v1/minha-conta/senha", "{}"),
                new Rota(HttpMethod.PUT, "/api/v1/minha-conta/usuario", "{}"),
                new Rota(HttpMethod.PUT, "/api/v1/marca", "{}"),
                new Rota(HttpMethod.POST, "/api/v1/marca/restauracao", null));
    }

    private Long dia;
    private Long lancamento;
    private Long item;
    private Long pedido;

    @BeforeEach
    void massa() {
        limpar();
        dia = jdbc.queryForObject("""
                INSERT INTO dia (data_inicio, hora_inicio, estado, data_hora_criacao, ativo)
                VALUES (CURRENT_DATE, '08:00', 'EM_ANDAMENTO', now(), true)
                RETURNING id
                """, Long.class);
        lancamento = jdbc.queryForObject("""
                INSERT INTO lancamento (dia_id, tipo, valor, canal, forma_pagamento, origem,
                                        registrado_em, data_hora_criacao, ativo)
                VALUES (?, 'VENDA', 15.00, 'WHATSAPP_BALCAO', 'PIX', 'MANUAL', now(), now(), true)
                RETURNING id
                """, Long.class, dia);
        item = jdbc.queryForObject("""
                INSERT INTO item_cardapio (nome, preco, data_hora_criacao, ativo)
                VALUES ('Marmita da massa', 25.00, now(), true)
                RETURNING id
                """, Long.class);
        pedido = jdbc.queryForObject("""
                INSERT INTO pedido (dia_id, numero, lancamento_id, cliente, registrado_em, data_hora_criacao, ativo)
                VALUES (?, 1, ?, 'Maria', now(), now(), true)
                RETURNING id
                """, Long.class, dia, lancamento);
    }

    @AfterEach
    void limpar() {
        jdbc.execute("DELETE FROM item_pedido");
        jdbc.execute("DELETE FROM pedido");
        jdbc.execute("DELETE FROM lancamento");
        jdbc.execute("DELETE FROM dia");
        jdbc.execute("DELETE FROM item_cardapio");
    }

    private ResponseEntity<String> chamar(TestRestTemplate cliente, Rota rota, String corpo) {
        String caminho = rota.caminho().replace("{dia}", dia.toString())
                .replace("{lancamento}", lancamento.toString()).replace("{item}", item.toString())
                .replace("{pedido}", pedido.toString());
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        String enviado = corpo == null
                ? null
                : corpo.replace("{dia}", dia.toString()).replace("{item}", item.toString());
        return cliente.exchange(url(caminho), rota.metodo(), new HttpEntity<>(enviado, cabecalhos), String.class);
    }

    /**
     * Fotografia completa das tabelas do caixa, do cardápio, dos pedidos, das contas, da marca (a
     * imagem pelo resumo, para a comparação não depender do arranjo de bytes) e do controle de
     * tentativas, para provar que nada foi gravado.
     */
    private List<Map<String, Object>> fotografia() {
        List<Map<String, Object>> linhas = new ArrayList<>();
        linhas.addAll(jdbc.queryForList("SELECT * FROM dia ORDER BY id"));
        linhas.addAll(jdbc.queryForList("SELECT * FROM lancamento ORDER BY id"));
        linhas.addAll(jdbc.queryForList("SELECT * FROM item_cardapio ORDER BY id"));
        linhas.addAll(jdbc.queryForList("SELECT * FROM pedido ORDER BY id"));
        linhas.addAll(jdbc.queryForList("SELECT * FROM item_pedido ORDER BY id"));
        linhas.addAll(jdbc.queryForList("SELECT * FROM conta_admin ORDER BY id"));
        linhas.addAll(jdbc.queryForList("SELECT id, nome, lema, whatsapp1, whatsapp2, instagram, cor, "
                + "md5(logo) AS logo, logo_tipo, logo_versao, data_hora_criacao, ativo FROM marca"));
        linhas.addAll(jdbc.queryForList("SELECT * FROM controle_login"));
        return linhas;
    }

    private Map<String, Supplier<TestRestTemplate>> clientesSemSessaoValida() {
        OffsetDateTime agora = agora();
        String encerrada = criarSessao(agora.minusHours(1), agora.plusHours(7));
        jdbc.update("UPDATE sessao_admin SET encerrada_em = ? WHERE token_resumo = ?", agora, resumoDe(encerrada));
        String vencida = criarSessao(agora.minusHours(9), agora.minusSeconds(1));
        Map<String, Supplier<TestRestTemplate>> clientes = new LinkedHashMap<>();
        clientes.put("sem cookie", this::restTemplateSemSessao);
        clientes.put("sessão encerrada", () -> comCookie(encerrada));
        clientes.put("sessão vencida", () -> comCookie(vencida));
        clientes.put("código inventado", () -> comCookie("codigo-inventado-que-nao-existe"));
        return clientes;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rotas")
    void semSessaoValidaRecebe401SemLerNemGravar(Rota rota) {
        long contagemDias = contar("dia");
        long contagemLancamentos = contar("lancamento");
        long contagemItens = contar("item_cardapio");
        long contagemPedidos = contar("pedido");
        List<Map<String, Object>> antes = fotografia();

        clientesSemSessaoValida().forEach((caso, cliente) -> {
            ResponseEntity<String> resposta = chamar(cliente.get(), rota, rota.corpo());
            assertEquals(401, resposta.getStatusCode().value(), rota + " " + caso);
            Map<?, ?> corpo = JSON.readValue(resposta.getBody(), Map.class);
            assertEquals(NAO_AUTENTICADO, corpo.get("mensagem"), rota + " " + caso);
            assertEquals(List.of(NAO_AUTENTICADO), corpo.get("erros"), rota + " " + caso);
            assertEquals("no-store", resposta.getHeaders().getCacheControl(), rota + " " + caso);
        });

        assertEquals(contagemDias, contar("dia"));
        assertEquals(contagemLancamentos, contar("lancamento"));
        assertEquals(contagemItens, contar("item_cardapio"));
        assertEquals(contagemPedidos, contar("pedido"));
        assertEquals(antes, fotografia());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rotas")
    void comSessaoARotaNaoRecebe401(Rota rota) {
        ResponseEntity<String> resposta = chamar(restTemplate, rota, rota.corpo());

        assertNotEquals(401, resposta.getStatusCode().value(), rota.toString());
    }

    @Test
    void corpoInvalidoSemSessaoRecebe401ENao400() {
        Rota lancar = new Rota(HttpMethod.POST, "/api/v1/dias/{dia}/lancamentos", null);
        List<Map<String, Object>> antes = fotografia();

        ResponseEntity<String> semSessao = chamar(restTemplateSemSessao(), lancar, "{isto não é json");
        ResponseEntity<String> vazio = chamar(restTemplateSemSessao(), lancar, "{}");

        assertEquals(401, semSessao.getStatusCode().value());
        assertEquals(401, vazio.getStatusCode().value());
        assertEquals(antes, fotografia());
        assertEquals(400, chamar(restTemplate, lancar, "{}").getStatusCode().value());
    }

    @Test
    void idEmFormatoInvalidoSemSessaoRecebe401ENao404() {
        Rota resumo = new Rota(HttpMethod.GET, "/api/v1/dias/abc/resumo", null);

        assertEquals(401, chamar(restTemplateSemSessao(), resumo, null).getStatusCode().value());
        assertEquals(404, chamar(restTemplate, resumo, null).getStatusCode().value());
    }

    @Test
    void cardapioSemSessaoRecebe401AntesDoCorpoDoParametroEDoId() {
        Rota cadastro = new Rota(HttpMethod.POST, "/api/v1/itens-cardapio", null);
        Rota relacao = new Rota(HttpMethod.GET, "/api/v1/itens-cardapio?inativos=talvez", null);
        Rota consulta = new Rota(HttpMethod.GET, "/api/v1/itens-cardapio/abc", null);
        Rota alteracao = new Rota(HttpMethod.PUT, "/api/v1/itens-cardapio/abc", null);
        Rota inativar = new Rota(HttpMethod.PATCH, "/api/v1/itens-cardapio/abc/inativar", null);
        Rota reativar = new Rota(HttpMethod.PATCH, "/api/v1/itens-cardapio/abc/reativar", null);
        List<Map<String, Object>> antes = fotografia();

        assertEquals(401, chamar(restTemplateSemSessao(), cadastro, "{\"nome\":\"\",\"preco\":\"abc\"}")
                .getStatusCode().value());
        assertEquals(401, chamar(restTemplateSemSessao(), relacao, null).getStatusCode().value());
        assertEquals(401, chamar(restTemplateSemSessao(), consulta, null).getStatusCode().value());
        assertEquals(401, chamar(restTemplateSemSessao(), alteracao, "{\"nome\":\"\"}").getStatusCode().value());
        assertEquals(401, chamar(restTemplateSemSessao(), alteracao, "{\"nome\":\"Item\",\"preco\":\"1.00\"}")
                .getStatusCode().value());
        assertEquals(401, chamar(restTemplateSemSessao(), inativar, null).getStatusCode().value());
        assertEquals(401, chamar(restTemplateSemSessao(), reativar, null).getStatusCode().value());
        assertEquals(antes, fotografia());

        assertEquals(400, chamar(restTemplate, cadastro, "{\"nome\":\"\",\"preco\":\"abc\"}")
                .getStatusCode().value());
        assertEquals(400, chamar(restTemplate, relacao, null).getStatusCode().value());
        assertEquals(404, chamar(restTemplate, inativar, null).getStatusCode().value());
        assertEquals(404, chamar(restTemplate, reativar, null).getStatusCode().value());
        assertEquals(404, chamar(restTemplate, consulta, null).getStatusCode().value());
        assertEquals(400, chamar(restTemplate, alteracao, "{\"nome\":\"\"}").getStatusCode().value());
        assertEquals(404, chamar(restTemplate, alteracao, "{\"nome\":\"Item\",\"preco\":\"1.00\"}")
                .getStatusCode().value());
    }

    @Test
    void pedidoSemSessaoRecebe401AntesDoCorpoEDoDia() {
        Rota pedido = new Rota(HttpMethod.POST, "/api/v1/dias/{dia}/pedidos", null);
        Rota diaInvalido = new Rota(HttpMethod.POST, "/api/v1/dias/abc/pedidos", null);
        String valido = "{\"cliente\":\"Maria\",\"canal\":\"IFOOD\",\"formaPagamento\":\"PIX\","
                + "\"total\":\"25.00\",\"itens\":[{\"itemCardapioId\":\"{item}\",\"quantidade\":1}]}";
        List<Map<String, Object>> antes = fotografia();
        long pedidos = contar("pedido");

        assertEquals(401, chamar(restTemplateSemSessao(), pedido, "{}").getStatusCode().value());
        assertEquals(401, chamar(restTemplateSemSessao(), pedido, "{isto não é json").getStatusCode().value());
        assertEquals(401, chamar(restTemplateSemSessao(), diaInvalido, valido).getStatusCode().value());
        assertEquals(antes, fotografia());
        assertEquals(pedidos, contar("pedido"));

        assertEquals(400, chamar(restTemplate, pedido, "{}").getStatusCode().value());
        assertEquals(404, chamar(restTemplate, diaInvalido, valido).getStatusCode().value());
        assertEquals(antes, fotografia());
    }

    @Test
    void leituraDoPedidoSemSessaoRecebe401AntesDoDiaEDoPedido() {
        Rota diaInvalido = new Rota(HttpMethod.GET, "/api/v1/dias/abc/pedidos/{pedido}", null);
        Rota pedidoInvalido = new Rota(HttpMethod.GET, "/api/v1/dias/{dia}/pedidos/abc", null);
        Rota pedidoInexistente = new Rota(HttpMethod.GET, "/api/v1/dias/{dia}/pedidos/999999999", null);
        List<Map<String, Object>> antes = fotografia();

        assertEquals(401, chamar(restTemplateSemSessao(), diaInvalido, null).getStatusCode().value());
        assertEquals(401, chamar(restTemplateSemSessao(), pedidoInvalido, null).getStatusCode().value());
        assertEquals(401, chamar(restTemplateSemSessao(), pedidoInexistente, null).getStatusCode().value());
        assertEquals(antes, fotografia());

        assertEquals(404, chamar(restTemplate, diaInvalido, null).getStatusCode().value());
        assertEquals(404, chamar(restTemplate, pedidoInvalido, null).getStatusCode().value());
        assertEquals(404, chamar(restTemplate, pedidoInexistente, null).getStatusCode().value());
        assertEquals(antes, fotografia());
    }

    @Test
    void listaECancelamentoSemSessaoRecebem401AntesDoDiaEDoPedido() {
        Rota listaDiaInvalido = new Rota(HttpMethod.GET, "/api/v1/dias/abc/pedidos", null);
        Rota listaDiaInexistente = new Rota(HttpMethod.GET, "/api/v1/dias/999999999/pedidos", null);
        Rota cancelarDiaInvalido = new Rota(HttpMethod.POST, "/api/v1/dias/abc/pedidos/{pedido}/cancelamento", null);
        Rota cancelarPedidoInvalido = new Rota(HttpMethod.POST, "/api/v1/dias/{dia}/pedidos/abc/cancelamento", null);
        Rota cancelarPedidoInexistente =
                new Rota(HttpMethod.POST, "/api/v1/dias/{dia}/pedidos/999999999/cancelamento", null);
        Rota cancelar = new Rota(HttpMethod.POST, "/api/v1/dias/{dia}/pedidos/{pedido}/cancelamento", null);
        List<Map<String, Object>> antes = fotografia();

        for (Rota rota : List.of(listaDiaInvalido, listaDiaInexistente, cancelarDiaInvalido, cancelarPedidoInvalido,
                cancelarPedidoInexistente, cancelar)) {
            assertEquals(401, chamar(restTemplateSemSessao(), rota, null).getStatusCode().value(), rota.toString());
        }
        assertEquals(antes, fotografia());

        assertEquals(404, chamar(restTemplate, listaDiaInvalido, null).getStatusCode().value());
        assertEquals(404, chamar(restTemplate, listaDiaInexistente, null).getStatusCode().value());
        assertEquals(404, chamar(restTemplate, cancelarDiaInvalido, null).getStatusCode().value());
        assertEquals(404, chamar(restTemplate, cancelarPedidoInvalido, null).getStatusCode().value());
        assertEquals(404, chamar(restTemplate, cancelarPedidoInexistente, null).getStatusCode().value());
        assertEquals(antes, fotografia());
    }

    @Test
    void itensVendidosSemSessaoRecebem401AntesDoDia() {
        Rota diaInvalido = new Rota(HttpMethod.GET, "/api/v1/dias/abc/itens-vendidos", null);
        Rota diaInexistente = new Rota(HttpMethod.GET, "/api/v1/dias/999999999/itens-vendidos", null);
        Rota relacao = new Rota(HttpMethod.GET, "/api/v1/dias/{dia}/itens-vendidos", null);

        for (Rota rota : List.of(diaInvalido, diaInexistente, relacao)) {
            assertEquals(401, chamar(restTemplateSemSessao(), rota, null).getStatusCode().value(), rota.toString());
        }

        assertEquals(404, chamar(restTemplate, diaInvalido, null).getStatusCode().value());
        assertEquals(404, chamar(restTemplate, diaInexistente, null).getStatusCode().value());
        assertEquals(200, chamar(restTemplate, relacao, null).getStatusCode().value());
    }

    @Test
    void contasSemSessaoRecebem401AntesDoCorpoEDoFormatoDoId() {
        List<Rota> rotas = List.of(
                new Rota(HttpMethod.POST, "/api/v1/contas", null),
                new Rota(HttpMethod.PUT, "/api/v1/contas/abc/senha", null),
                new Rota(HttpMethod.POST, "/api/v1/contas/abc/desativacao", null),
                new Rota(HttpMethod.POST, "/api/v1/contas/abc/reativacao", null),
                new Rota(HttpMethod.PUT, "/api/v1/minha-conta/senha", null),
                new Rota(HttpMethod.PUT, "/api/v1/minha-conta/usuario", null));
        List<Map<String, Object>> antes = fotografia();

        for (Rota rota : rotas) {
            assertEquals(401, chamar(restTemplateSemSessao(), rota, "{isto não é json").getStatusCode().value(),
                    rota.toString());
            assertEquals(401, chamar(restTemplateSemSessao(), rota, "{}").getStatusCode().value(), rota.toString());
        }
        assertEquals(antes, fotografia());

        assertEquals(400, chamar(restTemplate, rotas.get(0), "{isto não é json").getStatusCode().value());
        for (Rota rota : rotas.subList(1, 4)) {
            assertEquals(404, chamar(restTemplate, rota, "{}").getStatusCode().value(), rota.toString());
        }
        assertEquals(400, chamar(restTemplate, rotas.get(4), "{isto não é json").getStatusCode().value());
        assertEquals(400, chamar(restTemplate, rotas.get(5), "{}").getStatusCode().value());
        assertEquals(antes, fotografia());
    }

    @Test
    void contasComSessaoEPedidoIncompletoNaoMudamContaNemContamTentativa() {
        List<Map<String, Object>> antes = fotografia();

        rotas().filter(r -> r.caminho().startsWith("/api/v1/contas") || r.caminho().startsWith("/api/v1/minha-conta"))
                .forEach(rota -> {
                    int situacao = chamar(restTemplate, rota, rota.corpo()).getStatusCode().value();
                    assertTrue(situacao == 200 || situacao == 400 || situacao == 404, rota + " " + situacao);
                });

        assertEquals(antes, fotografia());
    }

    @Test
    void leituraDaMarcaELogoRespondemSemSessao() {
        List<Map<String, Object>> antes = fotografia();

        for (Supplier<TestRestTemplate> cliente : clientesSemSessaoValida().values()) {
            ResponseEntity<String> leitura =
                    chamar(cliente.get(), new Rota(HttpMethod.GET, "/api/v1/marca", null), null);
            assertEquals(200, leitura.getStatusCode().value());
            assertEquals("no-store", leitura.getHeaders().getCacheControl());
            ResponseEntity<String> logo =
                    chamar(cliente.get(), new Rota(HttpMethod.GET, "/api/v1/marca/logo", null), null);
            assertEquals(404, logo.getStatusCode().value());
            assertEquals("A marca usa a logo padrão.", JSON.readValue(logo.getBody(), Map.class).get("mensagem"));
        }

        assertEquals(antes, fotografia());
    }

    @Test
    void escritaDaMarcaSemSessaoRecebe401AntesDoCorpo() {
        Rota salvar = new Rota(HttpMethod.PUT, "/api/v1/marca", null);
        Rota restaurar = new Rota(HttpMethod.POST, "/api/v1/marca/restauracao", null);
        String valido = "{\"nome\":\"Casa da Ana\",\"lema\":\"Comida\",\"cor\":\"ERVA\"}";
        List<Map<String, Object>> antes = fotografia();

        assertEquals(401, chamar(restTemplateSemSessao(), salvar, "{isto não é json").getStatusCode().value());
        assertEquals(401, chamar(restTemplateSemSessao(), salvar, "{}").getStatusCode().value());
        assertEquals(401, chamar(restTemplateSemSessao(), salvar, valido).getStatusCode().value());
        assertEquals(401, chamar(restTemplateSemSessao(), restaurar, null).getStatusCode().value());
        assertEquals(401, chamar(restTemplateSemSessao(), new Rota(HttpMethod.DELETE, "/api/v1/marca", null), null)
                .getStatusCode().value());
        assertEquals(antes, fotografia());

        assertEquals(400, chamar(restTemplate, salvar, "{isto não é json").getStatusCode().value());
        assertEquals(400, chamar(restTemplate, salvar, "{}").getStatusCode().value());
        assertEquals(antes, fotografia());
    }

    @Test
    void enderecoInexistenteDeApiSemSessaoRecebe401() {
        Rota inexistente = new Rota(HttpMethod.GET, "/api/v1/nao-existe", null);

        assertEquals(401, chamar(restTemplateSemSessao(), inexistente, null).getStatusCode().value());
    }

    private long contar(String tabela) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela, Long.class);
    }
}
