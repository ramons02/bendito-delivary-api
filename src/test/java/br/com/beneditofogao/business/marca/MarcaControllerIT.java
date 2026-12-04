package br.com.beneditofogao.business.marca;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.json.JsonMapper;

/**
 * Identidade da marca pela API (HU-024, História 4; cenários 11, 13, 14 e 15 do guia rápido). A
 * linha única de {@code marca} é compartilhada pela suíte: cada teste começa e termina com o
 * padrão.
 */
class MarcaControllerIT extends AbstractIntegrationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String MARCA = "/api/v1/marca";
    private static final String LOGO = "/api/v1/marca/logo";
    private static final String RESTAURACAO = "/api/v1/marca/restauracao";
    private static final String CACHE_DA_LOGO = "public, max-age=31536000, immutable";

    private static final byte[] PNG = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 9, 8, 7};

    @BeforeEach
    @AfterEach
    void voltarAoPadrao() {
        jdbc.update("""
                UPDATE marca SET nome = ?, lema = ?, whatsapp1 = ?, whatsapp2 = ?, instagram = ?, cor = ?,
                                 logo = NULL, logo_tipo = NULL
                 WHERE id = 1
                """, MarcaPadrao.NOME, MarcaPadrao.LEMA, MarcaPadrao.WHATSAPP1, MarcaPadrao.WHATSAPP2,
                MarcaPadrao.INSTAGRAM, MarcaPadrao.COR);
    }

    private static Map<String, Object> padrao() {
        Map<String, Object> padrao = new LinkedHashMap<>();
        padrao.put("nome", "Bendito Fogão");
        padrao.put("lema", "Feito no dia, feito com amor!");
        padrao.put("whatsapp1", "62994007655");
        padrao.put("whatsapp2", "62993239352");
        padrao.put("instagram", "benditofogaocaseiro2026");
        padrao.put("cor", "LARANJA");
        padrao.put("logoVersao", null);
        return padrao;
    }

    private static String corpo(String nome, String lema, String whatsapp1, String whatsapp2, String instagram,
                                String cor, byte[] logo) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("nome", nome);
        corpo.put("lema", lema);
        corpo.put("whatsapp1", whatsapp1);
        corpo.put("whatsapp2", whatsapp2);
        corpo.put("instagram", instagram);
        corpo.put("cor", cor);
        if (logo != null) {
            corpo.put("logo", Base64.getEncoder().encodeToString(logo));
        }
        return JSON.writeValueAsString(corpo);
    }

    private static String casaDaAna(byte[] logo) {
        return corpo("Casa da Ana", "Comida de verdade", "(91) 98888-7777", "", "@casadaana", "erva", logo);
    }

    private ResponseEntity<String> enviar(TestRestTemplate cliente, HttpMethod metodo, String caminho, String corpo) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return cliente.exchange(url(caminho), metodo, new HttpEntity<>(corpo, cabecalhos), String.class);
    }

    private ResponseEntity<String> salvar(String corpo) {
        return enviar(restTemplate, HttpMethod.PUT, MARCA, corpo);
    }

    private ResponseEntity<String> lerSemSessao() {
        return restTemplateSemSessao().getForEntity(url(MARCA), String.class);
    }

    private ResponseEntity<byte[]> logoSemSessao(String versao) {
        return restTemplateSemSessao().getForEntity(url(LOGO + (versao == null ? "" : "?v=" + versao)), byte[].class);
    }

    private static Map<?, ?> json(ResponseEntity<String> resposta) {
        return JSON.readValue(resposta.getBody(), Map.class);
    }

    private Map<String, Object> linha() {
        return jdbc.queryForMap("SELECT id, nome, lema, whatsapp1, whatsapp2, instagram, cor, md5(logo) AS logo, "
                + "logo_tipo, logo_versao, ativo FROM marca");
    }

    private int versaoGravada() {
        return jdbc.queryForObject("SELECT logo_versao FROM marca WHERE id = 1", Integer.class);
    }

    @Test
    void leituraSemSessaoTrazOPadrao() {
        ResponseEntity<String> resposta = lerSemSessao();

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(padrao(), json(resposta));
        assertEquals(List.of("no-store"), resposta.getHeaders().get(HttpHeaders.CACHE_CONTROL));
    }

    @Test
    void salvarComSessaoELerSemSessaoTrazOsValoresNovos() {
        ResponseEntity<String> gravada = salvar(casaDaAna(null));

        assertEquals(200, gravada.getStatusCode().value());
        assertEquals(List.of("no-store"), gravada.getHeaders().get(HttpHeaders.CACHE_CONTROL));
        Map<String, Object> esperado = new LinkedHashMap<>();
        esperado.put("nome", "Casa da Ana");
        esperado.put("lema", "Comida de verdade");
        esperado.put("whatsapp1", "91988887777");
        esperado.put("whatsapp2", null);
        esperado.put("instagram", "casadaana");
        esperado.put("cor", "ERVA");
        esperado.put("logoVersao", null);
        assertEquals(esperado, json(gravada));
        assertEquals(esperado, json(lerSemSessao()));
    }

    @Test
    void logoPropriaSaiComOTipoEUmUnicoCabecalhoDeCache() {
        ResponseEntity<String> gravada = salvar(casaDaAna(PNG));
        Object versao = json(gravada).get("logoVersao");

        ResponseEntity<byte[]> logo = logoSemSessao(String.valueOf(versao));

        assertEquals(200, logo.getStatusCode().value());
        assertEquals(MediaType.IMAGE_PNG, logo.getHeaders().getContentType());
        assertArrayEquals(PNG, logo.getBody());
        assertEquals(List.of(CACHE_DA_LOGO), logo.getHeaders().get(HttpHeaders.CACHE_CONTROL));
        assertArrayEquals(PNG, logoSemSessao(null).getBody());
    }

    @Test
    void leituraELogoRespondemComOLoginBloqueado() {
        salvar(casaDaAna(JPEG));
        jdbc.update("UPDATE controle_login SET falhas_seguidas = 0, bloqueado_ate = now() + interval '1 hour' "
                + "WHERE id = 1");

        ResponseEntity<String> leitura = lerSemSessao();
        ResponseEntity<byte[]> logo = logoSemSessao("1");

        assertEquals(200, leitura.getStatusCode().value());
        assertEquals("Casa da Ana", json(leitura).get("nome"));
        assertEquals(200, logo.getStatusCode().value());
        assertEquals(MediaType.IMAGE_JPEG, logo.getHeaders().getContentType());
        assertArrayEquals(JPEG, logo.getBody());
    }

    @Test
    void logoVersaoSomaACadaLogoNovaEFicaSemLogo() {
        int antes = versaoGravada();

        Object primeira = json(salvar(casaDaAna(PNG))).get("logoVersao");
        Object segunda = json(salvar(casaDaAna(JPEG))).get("logoVersao");
        ResponseEntity<String> semLogo = salvar(corpo("Outro nome", "Outro lema", null, null, null, "CEU", null));

        assertEquals(antes + 1, primeira);
        assertEquals(antes + 2, segunda);
        assertEquals(antes + 2, json(semLogo).get("logoVersao"));
        assertEquals("Outro nome", json(semLogo).get("nome"));
        ResponseEntity<byte[]> logo = logoSemSessao(String.valueOf(antes + 2));
        assertEquals(MediaType.IMAGE_JPEG, logo.getHeaders().getContentType());
        assertArrayEquals(JPEG, logo.getBody());
    }

    @Test
    void logoNoPadraoResponde404() {
        ResponseEntity<String> resposta = restTemplateSemSessao().getForEntity(url(LOGO), String.class);

        assertEquals(404, resposta.getStatusCode().value());
        Map<?, ?> corpo = json(resposta);
        assertEquals(false, corpo.get("sucesso"));
        assertEquals("A marca usa a logo padrão.", corpo.get("mensagem"));
        assertEquals(List.of("A marca usa a logo padrão."), corpo.get("erros"));
    }

    @Test
    void restaurarDevolveOsSeteValoresDoPadraoDeUmaVez() {
        salvar(corpo("Casa da Ana", "Comida", "62981112222", null, null, "GOIABA", PNG));
        int versao = versaoGravada();

        ResponseEntity<String> restaurada = enviar(restTemplate, HttpMethod.POST, RESTAURACAO, "{isto é ignorado");

        assertEquals(200, restaurada.getStatusCode().value());
        assertEquals(padrao(), json(restaurada));
        assertEquals(padrao(), json(lerSemSessao()));
        assertEquals(404, logoSemSessao(null).getStatusCode().value());
        assertNull(linha().get("logo"));
        assertNull(linha().get("logo_tipo"));
        assertEquals(versao, versaoGravada());
        assertEquals(padrao(), json(enviar(restTemplate, HttpMethod.POST, RESTAURACAO, null)));
    }

    @Test
    void escritaSemSessaoRecebe401SemMudarALinha() {
        salvar(casaDaAna(PNG));
        Map<String, Object> antes = linha();

        ResponseEntity<String> salvar = enviar(restTemplateSemSessao(), HttpMethod.PUT, MARCA, casaDaAna(JPEG));
        ResponseEntity<String> restaurar = enviar(restTemplateSemSessao(), HttpMethod.POST, RESTAURACAO, null);

        for (ResponseEntity<String> resposta : List.of(salvar, restaurar)) {
            assertEquals(401, resposta.getStatusCode().value());
            assertEquals("Faça o login para continuar.", json(resposta).get("mensagem"));
        }
        assertEquals(antes, linha());
    }

    @Test
    void recusasDeCampoTemOCorpoExatoENaoGravam() {
        Map<String, Object> antes = linha();
        byte[] grande = Arrays.copyOf(PNG, 1_048_577);
        Map<String, String> casos = new LinkedHashMap<>();
        casos.put(corpo("", "Lema", null, null, null, "ERVA", null), "[nome] Informe o nome da marca.");
        casos.put(corpo("a".repeat(41), "Lema", null, null, null, "ERVA", null),
                "[nome] O nome da marca pode ter no máximo 40 caracteres.");
        casos.put(corpo("Casa", " ", null, null, null, "ERVA", null), "[lema] Informe o lema.");
        casos.put(corpo("Casa", "l".repeat(81), null, null, null, "ERVA", null),
                "[lema] O lema pode ter no máximo 80 caracteres.");
        casos.put(corpo("Casa", "Lema", "12345", null, null, "ERVA", null),
                "[whatsapp1] Informe o WhatsApp com DDD, 10 ou 11 números.");
        casos.put(corpo("Casa", "Lema", null, "123456789012", null, "ERVA", null),
                "[whatsapp2] Informe o WhatsApp com DDD, 10 ou 11 números.");
        casos.put(corpo("Casa", "Lema", null, null, "ana souza", "ERVA", null),
                "[instagram] Use só letras, números, ponto e sublinhado, até 30 caracteres.");
        casos.put(corpo("Casa", "Lema", null, null, null, "ROXO", null), "[cor] Escolha uma cor da lista.");
        casos.put(corpo("Casa", "Lema", null, null, null, "ERVA", "texto falsa.png".getBytes(StandardCharsets.UTF_8)),
                "[logo] Envie uma imagem PNG, JPEG ou WebP.");
        casos.put(corpo("Casa", "Lema", null, null, null, "ERVA", grande), "[logo] A imagem pode ter no máximo 1 MB.");
        List<String> falhas = new ArrayList<>();

        casos.forEach((corpo, mensagem) -> {
            ResponseEntity<String> resposta = salvar(corpo);
            Map<?, ?> json = json(resposta);
            if (resposta.getStatusCode().value() != 400 || !mensagem.equals(json.get("message"))
                    || !"WARNING".equals(json.get("severity")) || !Integer.valueOf(400).equals(json.get("status"))) {
                falhas.add(mensagem + " -> " + resposta.getStatusCode().value() + " " + resposta.getBody());
            }
        });

        assertEquals(List.of(), falhas);
        assertEquals(antes, linha());
    }

    @Test
    void corpoIlegivelRecebe400SemPrefixo() {
        Map<String, Object> antes = linha();

        ResponseEntity<String> resposta = salvar("{isto não é json");
        HttpHeaders texto = new HttpHeaders();
        texto.setContentType(MediaType.TEXT_PLAIN);
        ResponseEntity<String> outroTipo = restTemplate.exchange(url(MARCA), HttpMethod.PUT,
                new HttpEntity<>(casaDaAna(null), texto), String.class);

        for (ResponseEntity<String> r : List.of(resposta, outroTipo)) {
            assertEquals(400, r.getStatusCode().value());
            assertEquals("Não foi possível ler a identidade da marca.", json(r).get("message"));
        }
        assertEquals(antes, linha());
    }

    @Test
    void salvarERestaurarNaoMudamPedidosNemLancamentos() {
        jdbc.execute("DELETE FROM item_pedido");
        jdbc.execute("DELETE FROM pedido");
        jdbc.execute("DELETE FROM lancamento");
        jdbc.execute("DELETE FROM dia");
        Long dia = jdbc.queryForObject("""
                INSERT INTO dia (data_inicio, hora_inicio, estado, data_hora_criacao, ativo)
                VALUES (CURRENT_DATE, '08:00', 'EM_ANDAMENTO', now(), true)
                RETURNING id
                """, Long.class);
        Long lancamento = jdbc.queryForObject("""
                INSERT INTO lancamento (dia_id, tipo, valor, canal, forma_pagamento, origem,
                                        registrado_em, data_hora_criacao, ativo)
                VALUES (?, 'VENDA', 15.00, 'WHATSAPP_BALCAO', 'PIX', 'MANUAL', now(), now(), true)
                RETURNING id
                """, Long.class, dia);
        jdbc.update("""
                INSERT INTO pedido (dia_id, numero, lancamento_id, cliente, registrado_em, data_hora_criacao, ativo)
                VALUES (?, 1, ?, 'Maria', now(), now(), true)
                """, dia, lancamento);
        try {
            long pedidos = contar("pedido");
            long lancamentos = contar("lancamento");
            List<Map<String, Object>> antes = gravados();

            assertEquals(200, salvar(casaDaAna(PNG)).getStatusCode().value());
            assertEquals(pedidos, contar("pedido"));
            assertEquals(lancamentos, contar("lancamento"));
            assertEquals(antes, gravados());
            assertEquals(200, enviar(restTemplate, HttpMethod.POST, RESTAURACAO, null).getStatusCode().value());

            assertEquals(pedidos, contar("pedido"));
            assertEquals(lancamentos, contar("lancamento"));
            assertEquals(antes, gravados());
        } finally {
            jdbc.execute("DELETE FROM item_pedido");
            jdbc.execute("DELETE FROM pedido");
            jdbc.execute("DELETE FROM lancamento");
            jdbc.execute("DELETE FROM dia");
        }
    }

    private List<Map<String, Object>> gravados() {
        List<Map<String, Object>> linhas = new ArrayList<>();
        linhas.addAll(jdbc.queryForList("SELECT * FROM dia ORDER BY id"));
        linhas.addAll(jdbc.queryForList("SELECT * FROM lancamento ORDER BY id"));
        linhas.addAll(jdbc.queryForList("SELECT * FROM pedido ORDER BY id"));
        return linhas;
    }

    private long contar(String tabela) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela, Long.class);
    }
}
