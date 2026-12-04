package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import br.com.beneditofogao.business.dia.DiaMensagens;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

/**
 * Cenários 6, 8 (passo 3), 9 e 11 do guia rápido: o cancelamento pela API, as recusas na
 * ordem do contrato e o efeito nos totais. Prova também a guarda do dia no cancelamento
 * de pedido, pedida pela spec 002.
 */
class PedidoCancelamentoIT extends PedidoIntegrationTestBase {

    private static final String JA_CANCELADO = "Este pedido já foi cancelado.";

    private List<Map<String, Object>> pedidoEItens() {
        List<Map<String, Object>> linhas = new ArrayList<>();
        linhas.addAll(jdbc.queryForList("SELECT * FROM pedido ORDER BY id"));
        linhas.addAll(jdbc.queryForList("SELECT * FROM item_pedido ORDER BY id"));
        return linhas;
    }

    private Map<String, Object> vendaSemEstorno(Long lancamentoId) {
        Map<String, Object> linha = new HashMap<>(
                jdbc.queryForMap("SELECT * FROM lancamento WHERE id = ?", lancamentoId));
        linha.remove("estornado_em");
        return linha;
    }

    @Test
    void cancelaOPedidoEstornandoAVendaLigada() {
        Long dia = diaAtual();
        registrar(dia, pedidoPix("Ana", "56.00", item(marmitaGrande, 2)));
        Map<String, Object> registrado = restTemplate.postForEntity(url(pedidos(dia)),
                json(pedidoDinheiro("Bruno", "20.00", "20.00", item(marmitaPequena, 1))), Map.class).getBody();
        Long pedidoId = ((Number) registrado.get("id")).longValue();
        Long lancamentoId = ((Number) registrado.get("lancamentoId")).longValue();
        List<Map<String, Object>> pedidosAntes = pedidoEItens();
        Map<String, Object> vendaAntes = vendaSemEstorno(lancamentoId);

        ResponseEntity<Map> resposta = cancelar(dia, pedidoId);

        assertEquals(200, resposta.getStatusCode().value(), String.valueOf(resposta.getBody()));
        @SuppressWarnings("unchecked")
        Map<String, Object> cancelado = resposta.getBody();
        assertEquals(Boolean.TRUE, cancelado.get("cancelado"));
        OffsetDateTime gravado = estornadoEm(lancamentoId);
        assertNotNull(gravado);
        assertEquals(gravado.toInstant(), OffsetDateTime.parse((String) cancelado.get("canceladoEm")).toInstant());
        Map<String, Object> semCancelado = new HashMap<>(cancelado);
        semCancelado.put("cancelado", Boolean.FALSE);
        semCancelado.put("canceladoEm", null);
        assertEquals(registrado, semCancelado);

        assertEquals(pedidosAntes, pedidoEItens());
        assertEquals(vendaAntes, vendaSemEstorno(lancamentoId));
        assertEquals(cancelado, itensDaLista(listar(dia)).get(0));
    }

    @Test
    void oValorDoPedidoSaiDoResumoEAVendaFicaEstornadaNaListagem() {
        Long dia = diaAtual();
        registrar(dia, pedidoPix("Ana", "56.00", item(marmitaGrande, 2)));
        PedidoDTO bruno = registrar(dia, pedidoDinheiro("Bruno", "20.00", "20.00", item(marmitaPequena, 1)))
                .getBody();
        Map<?, ?> resumoAntes = restTemplate.getForEntity(url("/api/v1/dias/" + dia + "/resumo"), Map.class)
                .getBody();
        assertEquals("76.00", resumoAntes.get("totalEntradas"));
        assertEquals("20.00", resumoAntes.get("dinheiroEmGaveta"));

        assertEquals(200, cancelar(dia, bruno.getId()).getStatusCode().value());

        Map<?, ?> resumo = restTemplate.getForEntity(url("/api/v1/dias/" + dia + "/resumo"), Map.class).getBody();
        assertEquals("56.00", resumo.get("totalEntradas"));
        assertEquals("0.00", resumo.get("dinheiroEmGaveta"));
        Map<?, ?> movimentacoes = restTemplate.getForEntity(url("/api/v1/dias/" + dia + "/lancamentos"), Map.class)
                .getBody();
        @SuppressWarnings("unchecked")
        Map<String, Object> venda = ((List<Map<String, Object>>) movimentacoes.get("itens")).stream()
                .filter(l -> bruno.getLancamentoId().equals(((Number) l.get("id")).longValue()))
                .findFirst().orElseThrow();
        assertEquals(Boolean.TRUE, venda.get("estornado"));
        assertNotNull(venda.get("estornadoEm"));
    }

    @Test
    void oProximoPedidoRecebeOMaiorNumeroMaisUm() {
        Long dia = diaAtual();
        registrar(dia, pedidoPix("Ana", "28.00", item(marmitaGrande, 1)));
        PedidoDTO segundo = registrar(dia, pedidoPix("Bia", "20.00", item(marmitaPequena, 1))).getBody();
        assertEquals(200, cancelar(dia, segundo.getId()).getStatusCode().value());

        PedidoDTO terceiro = registrar(dia, pedidoPix("Caio", "8.00", item(sucoNatural, 1))).getBody();

        assertEquals(3, terceiro.getNumero());
        assertFalse(terceiro.isCancelado());
        assertNull(terceiro.getCanceladoEm());
    }

    @Test
    void corpoEnviadoEIgnorado() {
        Long dia = diaAtual();
        PedidoDTO pedido = registrar(dia, pedidoPix("Ana", "28.00", item(marmitaGrande, 1))).getBody();

        ResponseEntity<Map> resposta = restTemplate.postForEntity(url(cancelamento(dia, pedido.getId())),
                json(Map.of("cancelado", false, "lancamentoId", 1, "total", "0.00")), Map.class);

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(Boolean.TRUE, resposta.getBody().get("cancelado"));
        assertEquals("28.00", resposta.getBody().get("total"));
        assertEquals(pedido.getLancamentoId(), ((Number) resposta.getBody().get("lancamentoId")).longValue());
    }

    @Test
    void segundoCancelamentoERecusadoSemMudarOEstorno() {
        Long dia = diaAtual();
        PedidoDTO pedido = registrar(dia, pedidoPix("Ana", "28.00", item(marmitaGrande, 1))).getBody();
        assertEquals(200, cancelar(dia, pedido.getId()).getStatusCode().value());
        OffsetDateTime primeiro = estornadoEm(pedido.getLancamentoId());
        List<Map<String, Object>> antes = fotografia();

        assertRecusaNegocio(cancelar(dia, pedido.getId()), 422, JA_CANCELADO);

        assertEquals(primeiro, estornadoEm(pedido.getLancamentoId()));
        assertEquals(antes, fotografia());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "+17", "-1", "99999999999999999999", "inexistente"})
    void diaInvalidoOuInexistenteResponde404(String diaId) {
        Long dia = diaAtual();
        PedidoDTO pedido = registrar(dia, pedidoPix("Ana", "28.00", item(marmitaGrande, 1))).getBody();
        String caminho = switch (diaId) {
            case "+17" -> "+" + dia;
            case "inexistente" -> String.valueOf(dia + 999);
            default -> diaId;
        };
        List<Map<String, Object>> antes = fotografia();

        assertRecusaNegocio(cancelar(caminho, pedido.getId()), 404, DiaMensagens.DIA_NAO_ENCONTRADO);

        assertEquals(antes, fotografia());
    }

    @Test
    void diaEncerradoERecusadoAntesDoPedidoSemGravarNada() {
        Long dia = diaAtual();
        PedidoDTO pedido = registrar(dia, pedidoPix("Ana", "28.00", item(marmitaGrande, 1))).getBody();
        assertEquals(200, encerrar(dia).getStatusCode().value());
        List<Map<String, Object>> antes = fotografia();

        assertRecusaNegocio(cancelar(dia, pedido.getId()), 422, DiaMensagens.DIA_ENCERRADO);
        assertRecusaNegocio(cancelar(dia, 999999999), 422, DiaMensagens.DIA_ENCERRADO);
        assertRecusaNegocio(cancelar(dia, "abc"), 422, DiaMensagens.DIA_ENCERRADO);

        assertEquals(antes, fotografia());
        assertNull(estornadoEm(pedido.getLancamentoId()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "+3", "-1", "99999999999999999999", "inexistente", "outroDia"})
    void pedidoInvalidoInexistenteOuDeOutroDiaResponde404(String pedidoId) {
        Long anterior = diaAtual();
        PedidoDTO deOutroDia = registrar(anterior, pedidoPix("Ana", "28.00", item(marmitaGrande, 1))).getBody();
        assertEquals(200, encerrar(anterior).getStatusCode().value());
        Long dia = diaAtual();
        PedidoDTO pedido = registrar(dia, pedidoPix("Bia", "20.00", item(marmitaPequena, 1))).getBody();
        String caminho = switch (pedidoId) {
            case "+3" -> "+" + pedido.getId();
            case "inexistente" -> String.valueOf(pedido.getId() + 999);
            case "outroDia" -> deOutroDia.getId().toString();
            default -> pedidoId;
        };
        List<Map<String, Object>> antes = fotografia();

        assertRecusaNegocio(cancelar(dia, caminho), 404, MensagensPedido.PEDIDO_NAO_ENCONTRADO);

        assertEquals(antes, fotografia());
    }

    @Test
    void zerosAEsquerdaSaoAceitos() {
        Long dia = diaAtual();
        PedidoDTO pedido = registrar(dia, pedidoPix("Ana", "28.00", item(marmitaGrande, 1))).getBody();

        ResponseEntity<Map> resposta = cancelar("0" + dia, "00" + pedido.getId());

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(pedido.getId(), ((Number) resposta.getBody().get("id")).longValue());
        assertNotNull(estornadoEm(pedido.getLancamentoId()));
    }

    @Test
    void outrosMetodosRespondemErroSemGravar() {
        Long dia = diaAtual();
        PedidoDTO pedido = registrar(dia, pedidoPix("Ana", "28.00", item(marmitaGrande, 1))).getBody();
        List<Map<String, Object>> antes = fotografia();

        for (HttpMethod metodo : List.of(HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE)) {
            ResponseEntity<Map> resposta = chamar(metodo, dia, pedidoDoContrato());
            assertFalse(resposta.getStatusCode().is2xxSuccessful(), "/pedidos " + metodo);
        }
        for (HttpMethod metodo : List.of(HttpMethod.GET, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE)) {
            ResponseEntity<Map> resposta = restTemplate.exchange(url(cancelamento(dia, pedido.getId())), metodo,
                    json(Map.of()), Map.class);
            assertFalse(resposta.getStatusCode().is2xxSuccessful(), "/cancelamento " + metodo);
        }

        assertEquals(antes, fotografia());
        assertNull(estornadoEm(pedido.getLancamentoId()));
    }
}
