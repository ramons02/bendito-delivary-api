package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.dia.DiaMensagens;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

/** Cenários 6 e 7 (passos 2 a 4) do guia rápido: leitura de um pedido do dia pela API. */
class PedidoLeituraIT extends PedidoIntegrationTestBase {

    private static String pedido(Object diaId, Object pedidoId) {
        return pedidos(diaId) + "/" + pedidoId;
    }

    private ResponseEntity<Map> ler(Object diaId, Object pedidoId) {
        return restTemplate.getForEntity(url(pedido(diaId, pedidoId)), Map.class);
    }

    /** Registra o pedido do contrato e devolve a resposta 201 como mapa, campo a campo. */
    private Map<String, Object> registrarDoContrato(Long dia) {
        ResponseEntity<Map> resposta = restTemplate.postForEntity(url(pedidos(dia)), json(pedidoDoContrato()),
                Map.class);
        assertEquals(201, resposta.getStatusCode().value());
        @SuppressWarnings("unchecked")
        Map<String, Object> corpo = resposta.getBody();
        return corpo;
    }

    @Test
    void leOPedidoComTodosOsCamposIguaisAosDoRegistro() {
        Long dia = diaAtual();
        Map<String, Object> registrado = registrarDoContrato(dia);

        ResponseEntity<Map> resposta = ler(dia, registrado.get("id"));

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(registrado, resposta.getBody());
        assertEquals(Boolean.FALSE, resposta.getBody().get("cancelado"));
        assertTrue(resposta.getBody().containsKey("canceladoEm"));
        assertNull(resposta.getBody().get("canceladoEm"));
        assertEquals(Set.of("id", "diaId", "numero", "registradoEm", "cliente", "telefone", "observacao",
                "canal", "formaPagamento", "total", "valorRecebido", "troco", "lancamentoId", "cancelado",
                "canceladoEm", "itens"), Set.copyOf(resposta.getBody().keySet()));
        assertEquals("Maria", resposta.getBody().get("cliente"));
        assertEquals("64.00", resposta.getBody().get("total"));
        assertEquals("100.00", resposta.getBody().get("valorRecebido"));
        assertEquals("36.00", resposta.getBody().get("troco"));
    }

    @Test
    void osItensVemNaOrdemDoPedido() {
        Long dia = diaAtual();
        PedidoDTO registrado = registrar(dia, pedidoPix("Ana", "62.00",
                item(sucoNatural, 1), item(marmitaGrande, 1), item(refrigeranteLata, 1), item(marmitaPequena, 1)))
                .getBody();

        PedidoDTO lido = restTemplate.getForEntity(url(pedido(dia, registrado.getId())), PedidoDTO.class).getBody();

        assertEquals(List.of("Suco natural", "Marmita grande", "Refrigerante lata", "Marmita pequena"),
                lido.getItens().stream().map(ItemPedidoDTO::getNome).toList());
        assertNull(lido.getValorRecebido());
        assertNull(lido.getTroco());
        assertNull(lido.getObservacao());
        assertNull(lido.getTelefone());
    }

    @Test
    void nomeEPrecoGravadosNaoMudamQuandoOCardapioMuda() {
        Long dia = diaAtual();
        Map<String, Object> registrado = registrarDoContrato(dia);

        jdbc.update("UPDATE item_cardapio SET nome = 'Marmita G', preco = 30.00 WHERE id = ?", marmitaGrande);

        PedidoDTO lido = restTemplate.getForEntity(url(pedido(dia, registrado.get("id"))), PedidoDTO.class)
                .getBody();
        assertEquals("Marmita grande", lido.getItens().get(0).getNome());
        assertEquals("28.00", lido.getItens().get(0).getPrecoUnitario());
        assertEquals("56.00", lido.getItens().get(0).getSubtotal());
        assertEquals("64.00", lido.getTotal());
    }

    @Test
    void continuaLidoDepoisDoEncerramentoDoDia() {
        Long dia = diaAtual();
        Map<String, Object> registrado = registrarDoContrato(dia);

        assertEquals(200, encerrar(dia).getStatusCode().value());

        ResponseEntity<Map> resposta = ler(dia, registrado.get("id"));
        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(registrado, resposta.getBody());
    }

    @Test
    void zerosAEsquerdaNoDiaENoPedidoSaoAceitos() {
        Long dia = diaAtual();
        Map<String, Object> registrado = registrarDoContrato(dia);

        ResponseEntity<Map> resposta = ler("00" + dia, "0" + registrado.get("id"));

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(registrado, resposta.getBody());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "+DIA", "-1", "99999999999999999999", "inexistente"})
    void diaInvalidoOuInexistenteResponde404(String caso) {
        Long dia = diaAtual();
        Map<String, Object> registrado = registrarDoContrato(dia);
        List<Map<String, Object>> antes = fotografia();
        String diaId = switch (caso) {
            case "+DIA" -> "+" + dia;
            case "inexistente" -> String.valueOf(dia + 1000);
            default -> caso;
        };

        ResponseEntity<Map> resposta = ler(diaId, registrado.get("id"));

        assertRecusaNegocio(resposta, 404, DiaMensagens.DIA_NAO_ENCONTRADO);
        assertEquals(antes, fotografia());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "+PEDIDO", "-1", "99999999999999999999", "inexistente"})
    void pedidoInvalidoOuInexistenteResponde404(String caso) {
        Long dia = diaAtual();
        Map<String, Object> registrado = registrarDoContrato(dia);
        List<Map<String, Object>> antes = fotografia();
        String pedidoId = switch (caso) {
            case "+PEDIDO" -> "+" + registrado.get("id");
            case "inexistente" -> String.valueOf(((Number) registrado.get("id")).longValue() + 1000);
            default -> caso;
        };

        ResponseEntity<Map> resposta = ler(dia, pedidoId);

        assertRecusaNegocio(resposta, 404, MensagensPedido.PEDIDO_NAO_ENCONTRADO);
        assertEquals(antes, fotografia());
    }

    @Test
    void pedidoDeOutroDiaNaoEEncontrado() {
        Long diaAntigo = diaAtual();
        Map<String, Object> doDiaAntigo = registrarDoContrato(diaAntigo);
        assertEquals(200, encerrar(diaAntigo).getStatusCode().value());
        Long diaNovo = diaAtual();
        Map<String, Object> doDiaNovo = registrarDoContrato(diaNovo);

        assertRecusaNegocio(ler(diaNovo, doDiaAntigo.get("id")), 404, MensagensPedido.PEDIDO_NAO_ENCONTRADO);
        assertRecusaNegocio(ler(diaAntigo, doDiaNovo.get("id")), 404, MensagensPedido.PEDIDO_NAO_ENCONTRADO);
        assertEquals(200, ler(diaAntigo, doDiaAntigo.get("id")).getStatusCode().value());
        assertEquals(200, ler(diaNovo, doDiaNovo.get("id")).getStatusCode().value());
    }

    @Test
    void escritaNoCaminhoDoPedidoERecusadaSemMudarNada() {
        Long dia = diaAtual();
        Map<String, Object> registrado = registrarDoContrato(dia);
        long pedidos = contar("pedido");
        long itens = contar("item_pedido");
        long lancamentos = contar("lancamento");
        List<Map<String, Object>> antes = fotografia();

        for (HttpMethod metodo : List.of(HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE)) {
            ResponseEntity<Map> resposta = restTemplate.exchange(url(pedido(dia, registrado.get("id"))), metodo,
                    json(pedidoDoContrato()), Map.class);
            assertFalse(resposta.getStatusCode().is2xxSuccessful(), metodo.name());
        }

        assertEquals(pedidos, contar("pedido"));
        assertEquals(itens, contar("item_pedido"));
        assertEquals(lancamentos, contar("lancamento"));
        assertEquals(antes, fotografia());
    }

    @Test
    void lerNaoMudaNada() {
        Long dia = diaAtual();
        Map<String, Object> registrado = registrarDoContrato(dia);
        List<Map<String, Object>> antes = fotografia();

        for (int i = 0; i < 3; i++) {
            assertEquals(200, ler(dia, registrado.get("id")).getStatusCode().value());
        }

        assertEquals(antes, fotografia());
    }
}
