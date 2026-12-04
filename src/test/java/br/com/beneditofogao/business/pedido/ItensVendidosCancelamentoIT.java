package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/**
 * Ponta a ponta do pedido cancelado fora da relação: o cancelado é o pedido cuja venda
 * ligada foi estornada, pela lista de pedidos ou pela listagem de movimentações, sem
 * nenhuma escrita a mais.
 */
class ItensVendidosCancelamentoIT extends PedidoIntegrationTestBase {

    private PedidoDTO registrarOk(Long diaId, Object corpo) {
        ResponseEntity<PedidoDTO> resposta = registrar(diaId, corpo);
        assertEquals(201, resposta.getStatusCode().value(), String.valueOf(resposta.getBody()));
        return resposta.getBody();
    }

    private BigDecimal somaDasVendasDePedidoValidas(Long diaId) {
        return jdbc.queryForObject("""
                SELECT COALESCE(SUM(valor), 0) FROM lancamento
                 WHERE dia_id = ? AND origem = 'PEDIDO' AND estornado_em IS NULL
                """, BigDecimal.class, diaId);
    }

    private void assertTotalIgualAsVendas(Long diaId) {
        String total = (String) ((Map<?, ?>) itensVendidos(diaId).getBody().get("total")).get("valor");
        assertEquals(0, somaDasVendasDePedidoValidas(diaId).compareTo(new BigDecimal(total)), total);
    }

    @Test
    void cancelarPelaListaDePedidosTiraOsItensDoPedido() {
        Long dia = diaAtual();
        registrarOk(dia, pedidoPix("Ana", "64.00", item(marmitaGrande, 2), item(sucoNatural, 1)));
        PedidoDTO bia = registrarOk(dia, pedidoPix("Bia", "28.00", item(marmitaGrande, 1)));
        assertEquals(201, vendaSemPedido(dia, "30.00").getStatusCode().value());

        assertEquals(200, cancelar(dia, bia.getId()).getStatusCode().value());

        assertRelacao(dia, itensVendidos(dia), 3, "64.00", List.of(
                linha("Marmita grande", 2, "56.00"),
                linha("Suco natural", 1, "8.00")));
        assertTotalIgualAsVendas(dia);
    }

    @Test
    void estornarAVendaPelaListagemTiraOsItensDoPedido() {
        Long dia = diaAtual();
        PedidoDTO ana = registrarOk(dia, pedidoPix("Ana", "64.00", item(marmitaGrande, 2), item(sucoNatural, 1)));
        registrarOk(dia, pedidoPix("Bia", "28.00", item(marmitaGrande, 1)));

        assertEquals(200, estornarVenda(dia, ana.getLancamentoId()).getStatusCode().value());

        assertRelacao(dia, itensVendidos(dia), 1, "28.00", List.of(linha("Marmita grande", 1, "28.00")));
        assertTotalIgualAsVendas(dia);
    }

    @Test
    void todosOsPedidosCanceladosDeixamARelacaoVaziaEZerada() {
        Long dia = diaAtual();
        PedidoDTO ana = registrarOk(dia, pedidoPix("Ana", "64.00", item(marmitaGrande, 2), item(sucoNatural, 1)));
        PedidoDTO bia = registrarOk(dia, pedidoPix("Bia", "28.00", item(marmitaGrande, 1)));

        assertEquals(200, cancelar(dia, ana.getId()).getStatusCode().value());
        assertEquals(200, estornarVenda(dia, bia.getLancamentoId()).getStatusCode().value());

        assertRelacao(dia, itensVendidos(dia), 0, "0.00", List.of());
        assertTotalIgualAsVendas(dia);
    }

    @Test
    void totalIgualASomaDasVendasDosPedidosNaoCancelados() {
        Long dia = diaAtual();
        registrarOk(dia, pedidoDinheiro("Ana", "64.00", "100.00", item(marmitaGrande, 2), item(sucoNatural, 1)));
        PedidoDTO bia = registrarOk(dia, pedidoPix("Bia", "46.00", item(refrigeranteLata, 3), item(marmitaGrande, 1)));
        registrarOk(dia, pedidoPix("Caio", "20.00", item(marmitaPequena, 1)));
        assertEquals(201, vendaSemPedido(dia, "30.00").getStatusCode().value());
        assertTotalIgualAsVendas(dia);

        assertEquals(200, cancelar(dia, bia.getId()).getStatusCode().value());

        assertTotalIgualAsVendas(dia);
        assertRelacao(dia, itensVendidos(dia), 4, "84.00", List.of(
                linha("Marmita grande", 2, "56.00"),
                linha("Marmita pequena", 1, "20.00"),
                linha("Suco natural", 1, "8.00")));
    }
}
