package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.pedido.PedidoDTO;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/**
 * Ponta a ponta do bloco de itens vendidos no CSV do detalhe, com pedidos reais: o
 * bloco fica entre o resumo e as movimentações, só com os pedidos não cancelados, e não
 * sai quando todos os pedidos foram cancelados.
 */
class ExportacaoItensVendidosIT extends PedidosDoDiaIntegrationTestBase {

    private static final String CABECALHO_MOVIMENTACOES =
            "Horário;Tipo;Descrição;Canal ou categoria;Pagamento ou origem;Valor;Situação;Estornada em";

    @Test
    void blocoEntreOResumoEAsMovimentacoesSoComOsNaoCancelados() {
        Long dia = criarDiaAtual().getId();
        pedido(dia, "Ana", "PIX", "70.00", item(marmitaGrande, 2), item(sucoNatural, 1), item(refrigeranteLata, 1));
        PedidoDTO bia = pedido(dia, "Bia", "DINHEIRO", "60.00", item(marmitaPequena, 3));
        cancelarPedido(dia, bia.getId());
        encerrarDia(dia);

        ResponseEntity<byte[]> resposta = exportarDetalhe(dia);

        assertEquals(200, resposta.getStatusCode().value());
        List<String> linhas = linhas(resposta);
        int inicio = linhas.indexOf("Itens vendidos");
        assertEquals("", linhas.get(inicio - 1));
        assertTrue(linhas.get(inicio - 2).startsWith("Situação;"), linhas.toString());
        assertEquals(List.of(
                "Itens vendidos",
                "Item;Quantidade;Valor",
                "\"Marmita grande\";2;56,00",
                "\"Refrigerante lata\";1;6,00",
                "\"Suco natural\";1;8,00",
                "",
                CABECALHO_MOVIMENTACOES), linhas.subList(inicio, inicio + 7));
    }

    @Test
    void diaComTodosOsPedidosCanceladosNaoTemBloco() {
        Long dia = criarDiaAtual().getId();
        PedidoDTO ana = pedido(dia, "Ana", "PIX", "28.00", item(marmitaGrande, 1));
        PedidoDTO bia = pedido(dia, "Bia", "PIX", "8.00", item(sucoNatural, 1));
        cancelarPedido(dia, ana.getId());
        cancelarPedido(dia, bia.getId());
        encerrarDia(dia);

        List<String> linhas = linhas(exportarDetalhe(dia));

        assertFalse(linhas.contains("Itens vendidos"), linhas.toString());
        int situacao = linhas.indexOf(linhas.stream().filter(l -> l.startsWith("Situação;")).findFirst()
                .orElseThrow());
        assertEquals("", linhas.get(situacao + 1));
        assertEquals(CABECALHO_MOVIMENTACOES, linhas.get(situacao + 2));
    }
}
