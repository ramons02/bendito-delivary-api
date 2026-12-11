package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/** Cenário 8 do guia rápido: o pedido com a venda ligada estornada é lido como cancelado. */
class PedidoCanceladoIT extends PedidoIntegrationTestBase {

    private ResponseEntity<Map> ler(Object diaId, Object pedidoId) {
        return restTemplate.getForEntity(url(pedidos(diaId) + "/" + pedidoId), Map.class);
    }

    @Test
    void depoisDoEstornoDaVendaLigadaOPedidoVemCancelado() {
        Long dia = diaAtual();
        PedidoDTO registrado = registrar(dia, pedidoDoContrato()).getBody();
        @SuppressWarnings("unchecked")
        Map<String, Object> antes = ler(dia, registrado.getId()).getBody();
        assertEquals(Boolean.FALSE, antes.get("cancelado"));

        ResponseEntity<Map> estorno = restTemplate.postForEntity(
                url("/api/v1/dias/" + dia + "/lancamentos/" + registrado.getLancamentoId() + "/estorno"), null,
                Map.class);
        assertEquals(200, estorno.getStatusCode().value(), String.valueOf(estorno.getBody()));

        ResponseEntity<Map> resposta = ler(dia, registrado.getId());

        assertEquals(200, resposta.getStatusCode().value());
        @SuppressWarnings("unchecked")
        Map<String, Object> depois = resposta.getBody();
        assertEquals(Boolean.TRUE, depois.get("cancelado"));
        String canceladoEm = (String) depois.get("canceladoEm");
        assertNotNull(canceladoEm);
        OffsetDateTime gravado = jdbc.queryForObject(
                "SELECT estornado_em FROM lancamento WHERE id = ?", OffsetDateTime.class,
                registrado.getLancamentoId());
        assertEquals(gravado.toInstant(), OffsetDateTime.parse(canceladoEm).toInstant());
        assertEquals(estorno.getBody().get("estornadoEm"), canceladoEm);

        Map<String, Object> semCancelado = new HashMap<>(depois);
        semCancelado.put("cancelado", Boolean.FALSE);
        semCancelado.put("canceladoEm", null);
        assertEquals(antes, semCancelado);
    }

    @Test
    void oCanceladoValeTambemDepoisDoEncerramentoDoDia() {
        Long dia = diaAtual();
        PedidoDTO cancelado = registrar(dia, pedidoPix("Ana", "8.00", item(sucoNatural, 1))).getBody();
        PedidoDTO ativo = registrar(dia, pedidoPix("Bia", "28.00", item(marmitaGrande, 1))).getBody();
        assertEquals(200, restTemplate.postForEntity(
                url("/api/v1/dias/" + dia + "/lancamentos/" + cancelado.getLancamentoId() + "/estorno"), null,
                Map.class).getStatusCode().value());

        assertEquals(200, encerrar(dia).getStatusCode().value());

        assertEquals(Boolean.TRUE, ler(dia, cancelado.getId()).getBody().get("cancelado"));
        assertEquals(Boolean.FALSE, ler(dia, ativo.getId()).getBody().get("cancelado"));
        assertEquals(null, ler(dia, ativo.getId()).getBody().get("canceladoEm"));
    }
}
