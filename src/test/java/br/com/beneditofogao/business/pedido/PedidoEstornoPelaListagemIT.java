package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/**
 * Cenário 7 do guia rápido: estornar a venda pela listagem de movimentações cancela o
 * pedido, e os dois caminhos recusam o que o outro já fez com a própria mensagem.
 */
class PedidoEstornoPelaListagemIT extends PedidoIntegrationTestBase {

    @Test
    void estornarAVendaPelaListagemCancelaOPedido() {
        Long dia = diaAtual();
        PedidoDTO pedido = registrar(dia, pedidoPix("Duda", "28.00", item(marmitaGrande, 1))).getBody();

        ResponseEntity<Map> estorno = estornarVenda(dia, pedido.getLancamentoId());
        assertEquals(200, estorno.getStatusCode().value(), String.valueOf(estorno.getBody()));

        Map<String, Object> linha = itensDaLista(listar(dia)).get(0);
        assertEquals(Boolean.TRUE, linha.get("cancelado"));
        assertEquals(estorno.getBody().get("estornadoEm"), linha.get("canceladoEm"));
        assertEquals(estornadoEm(pedido.getLancamentoId()).toInstant(),
                OffsetDateTime.parse((String) linha.get("canceladoEm")).toInstant());
    }

    @Test
    void cancelarOPedidoComAVendaJaEstornadaERecusado() {
        Long dia = diaAtual();
        PedidoDTO pedido = registrar(dia, pedidoPix("Duda", "28.00", item(marmitaGrande, 1))).getBody();
        assertEquals(200, estornarVenda(dia, pedido.getLancamentoId()).getStatusCode().value());
        OffsetDateTime estornado = estornadoEm(pedido.getLancamentoId());

        assertRecusaNegocio(cancelar(dia, pedido.getId()), 422, "Este pedido já foi cancelado.");

        assertEquals(estornado, estornadoEm(pedido.getLancamentoId()));
    }

    @Test
    void estornarAVendaDeUmPedidoCanceladoPelaListaERecusado() {
        Long dia = diaAtual();
        PedidoDTO pedido = registrar(dia, pedidoPix("Duda", "28.00", item(marmitaGrande, 1))).getBody();
        assertEquals(200, cancelar(dia, pedido.getId()).getStatusCode().value());
        OffsetDateTime cancelado = estornadoEm(pedido.getLancamentoId());

        assertRecusaNegocio(estornarVenda(dia, pedido.getLancamentoId()), 422, "Esta movimentação já foi estornada.");

        assertEquals(cancelado, estornadoEm(pedido.getLancamentoId()));
    }

    @Test
    void estornarUmaVendaManualNaoMudaNenhumPedido() {
        Long dia = diaAtual();
        PedidoDTO pedido = registrar(dia, pedidoPix("Duda", "28.00", item(marmitaGrande, 1))).getBody();
        Map<String, Object> venda = new LinkedHashMap<>();
        venda.put("tipo", "VENDA");
        venda.put("valor", "15.00");
        venda.put("canal", "WHATSAPP_BALCAO");
        venda.put("formaPagamento", "PIX");
        ResponseEntity<Map> manual = restTemplate.postForEntity(url("/api/v1/dias/" + dia + "/lancamentos"),
                json(venda), Map.class);
        assertEquals(201, manual.getStatusCode().value(), String.valueOf(manual.getBody()));
        List<Map<String, Object>> listaAntes = itensDaLista(listar(dia));

        assertEquals(200, estornarVenda(dia, manual.getBody().get("id")).getStatusCode().value());

        assertEquals(listaAntes, itensDaLista(listar(dia)));
        assertEquals(Boolean.FALSE, listaAntes.get(0).get("cancelado"));
        assertNull(estornadoEm(pedido.getLancamentoId()));
        assertNotNull(estornadoEm(((Number) manual.getBody().get("id")).longValue()));
    }
}
