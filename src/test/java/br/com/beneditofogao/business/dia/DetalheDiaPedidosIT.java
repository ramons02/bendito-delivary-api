package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.lancamento.LancamentoDTO;
import br.com.beneditofogao.business.pedido.PedidoDTO;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Ponta a ponta dos pedidos e dos itens vendidos no detalhe do dia encerrado, com o dia
 * do cenário 11 do guia rápido do detalhe: três pedidos, o terceiro cancelado.
 */
class DetalheDiaPedidosIT extends PedidosDoDiaIntegrationTestBase {

    private PedidoDTO ana;
    private PedidoDTO bruno;
    private PedidoDTO carla;

    private Long diaDoCenario11() {
        Long dia = criarDiaAtual().getId();
        ana = pedido(dia, "Ana", "PIX", "56.00", item(marmitaGrande, 2));
        bruno = pedido(dia, "Bruno", "DINHEIRO", "20.00", item(marmitaPequena, 1));
        carla = pedido(dia, "Carla", "PIX", "28.00", item(marmitaGrande, 1));
        cancelarPedido(dia, carla.getId());
        encerrarDia(dia);
        return dia;
    }

    @Test
    void itensVendidosSoDosPedidosNaoCanceladosComOTotal() {
        DetalheDiaDTO detalhe = detalhe(diaDoCenario11()).getBody();

        assertEquals(List.of(new ItemVendidoDetalheDTO("Marmita grande", 2, "56.00"),
                new ItemVendidoDetalheDTO("Marmita pequena", 1, "20.00")), detalhe.itensVendidos());
        assertEquals(new ItensVendidosTotalDTO(3, "76.00"), detalhe.itensVendidosTotal());
    }

    @Test
    void pedidosDoMaisRecenteParaOMaisAntigoComTodosOsCampos() {
        Long dia = diaDoCenario11();

        List<PedidoDetalheDTO> pedidos = detalhe(dia).getBody().pedidos();

        assertEquals(List.of(
                new PedidoDetalheDTO(carla.getId(), 3, carla.getRegistradoEm(), "Carla", 1, "PIX", "28.00", true),
                new PedidoDetalheDTO(bruno.getId(), 2, bruno.getRegistradoEm(), "Bruno", 1, "DINHEIRO", "20.00",
                        false),
                new PedidoDetalheDTO(ana.getId(), 1, ana.getRegistradoEm(), "Ana", 2, "PIX", "56.00", false)),
                pedidos);
    }

    @Test
    void totalDosItensIgualASomaDosPedidosNaoCancelados() {
        DetalheDiaDTO detalhe = detalhe(diaDoCenario11()).getBody();

        BigDecimal soma = detalhe.pedidos().stream()
                .filter(p -> !p.cancelado())
                .map(p -> new BigDecimal(p.total()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, soma.compareTo(new BigDecimal(detalhe.itensVendidosTotal().valor())));
        assertEquals(detalhe.itensVendidos().stream().mapToInt(ItemVendidoDetalheDTO::quantidade).sum(),
                detalhe.itensVendidosTotal().quantidade());
    }

    @Test
    void vendaDoPedidoCanceladoEstornadaNasMovimentacoes() {
        DetalheDiaDTO detalhe = detalhe(diaDoCenario11()).getBody();

        LancamentoDTO vendaDaCarla = detalhe.movimentacoes().stream()
                .filter(m -> m.getId().equals(carla.getLancamentoId()))
                .findFirst().orElseThrow();
        assertTrue(vendaDaCarla.isEstornado());
        assertFalse(detalhe.movimentacoes().stream()
                .filter(m -> m.getId().equals(ana.getLancamentoId()))
                .findFirst().orElseThrow().isEstornado());
    }

    @Test
    void precoENomeGravadosMesmoDepoisDeMudarOCardapio() {
        Long dia = diaDoCenario11();
        DetalheDiaDTO antes = detalhe(dia).getBody();

        jdbc.update("UPDATE item_cardapio SET preco = 99.00, nome = 'Marmita família' WHERE id = ?", marmitaGrande);
        DetalheDiaDTO depois = detalhe(dia).getBody();

        assertEquals(antes.itensVendidos(), depois.itensVendidos());
        assertEquals(antes.itensVendidosTotal(), depois.itensVendidosTotal());
        assertEquals(antes.pedidos(), depois.pedidos());
    }

    @Test
    void diaSemPedidosTemAsListasVaziasEOTotalZerado() {
        Long dia = criarDiaAtual().getId();
        registrarVenda(dia, "30.00", "PIX");
        encerrarDia(dia);

        DetalheDiaDTO detalhe = detalhe(dia).getBody();

        assertTrue(detalhe.pedidos().isEmpty());
        assertTrue(detalhe.itensVendidos().isEmpty());
        assertEquals(new ItensVendidosTotalDTO(0, "0.00"), detalhe.itensVendidosTotal());
    }

    @Test
    void diaComTodosOsPedidosCanceladosTemOPedidoMarcadoEItensVazios() {
        Long dia = criarDiaAtual().getId();
        PedidoDTO unico = pedido(dia, "Ana", "PIX", "36.00", item(marmitaGrande, 1), item(sucoNatural, 1));
        cancelarPedido(dia, unico.getId());
        encerrarDia(dia);

        DetalheDiaDTO detalhe = detalhe(dia).getBody();

        assertEquals(List.of(new PedidoDetalheDTO(unico.getId(), 1, unico.getRegistradoEm(), "Ana", 2, "PIX",
                "36.00", true)), detalhe.pedidos());
        assertTrue(detalhe.itensVendidos().isEmpty());
        assertEquals(new ItensVendidosTotalDTO(0, "0.00"), detalhe.itensVendidosTotal());
    }

    @Test
    void pedidosDeOutroDiaNaoEntram() {
        Long dia = diaDoCenario11();
        Long novo = criarDiaAtual().getId();
        pedido(novo, "Davi", "PIX", "6.00", item(refrigeranteLata, 1));

        DetalheDiaDTO detalhe = detalhe(dia).getBody();

        assertEquals(3, detalhe.pedidos().size());
        assertEquals(new ItensVendidosTotalDTO(3, "76.00"), detalhe.itensVendidosTotal());
    }
}
