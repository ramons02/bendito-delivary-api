package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/**
 * A mesma relação em todos os lugares: para o mesmo dia encerrado, a rota da relação, o
 * detalhe do dia e o bloco do CSV do detalhe têm os mesmos nomes, na mesma ordem, com as
 * mesmas quantidades e os mesmos valores, e nada muda quando o cardápio muda.
 */
class ItensVendidosCoerenciaIT extends PedidoIntegrationTestBase {

    private PedidoDTO registrarOk(Long diaId, Object corpo) {
        ResponseEntity<PedidoDTO> resposta = registrar(diaId, corpo);
        assertEquals(201, resposta.getStatusCode().value(), String.valueOf(resposta.getBody()));
        return resposta.getBody();
    }

    /** Dia do cenário 11 do detalhe, com um item a mais para o desempate pelo nome, encerrado. */
    private Long diaEncerradoComPedidos() {
        Long dia = diaAtual();
        registrarOk(dia, pedidoPix("Ana", "56.00", item(marmitaGrande, 2)));
        registrarOk(dia, pedidoDinheiro("Bruno", "26.00", "50.00", item(marmitaPequena, 1), item(refrigeranteLata, 1)));
        PedidoDTO carla = registrarOk(dia, pedidoPix("Carla", "36.00", item(marmitaGrande, 1), item(sucoNatural, 1)));
        registrarOk(dia, pedidoPix("Davi", "8.00", item(sucoNatural, 1)));
        assertEquals(201, vendaSemPedido(dia, "30.00").getStatusCode().value());
        assertEquals(200, cancelar(dia, carla.getId()).getStatusCode().value());
        assertEquals(200, encerrar(dia).getStatusCode().value());
        return dia;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> itensDaRota(Long dia) {
        return (List<Map<String, Object>>) itensVendidos(dia).getBody().get("itens");
    }

    private Map<?, ?> totalDaRota(Long dia) {
        return (Map<?, ?>) itensVendidos(dia).getBody().get("total");
    }

    private Map<?, ?> detalhe(Long dia) {
        ResponseEntity<Map> resposta = restTemplate.getForEntity(url("/api/v1/dias/" + dia + "/detalhe"), Map.class);
        assertEquals(200, resposta.getStatusCode().value(), String.valueOf(resposta.getBody()));
        return resposta.getBody();
    }

    /** As linhas do bloco de itens vendidos do CSV, entre o cabeçalho do bloco e a linha vazia. */
    private List<String> blocoDoCsv(Long dia) {
        ResponseEntity<byte[]> resposta = restTemplate.getForEntity(url("/api/v1/dias/" + dia + "/exportacao"),
                byte[].class);
        assertEquals(200, resposta.getStatusCode().value());
        List<String> linhas = List.of(new String(resposta.getBody(), StandardCharsets.UTF_8).split("\r\n"));
        int inicio = linhas.indexOf("Item;Quantidade;Valor") + 1;
        return linhas.subList(inicio, linhas.subList(inicio, linhas.size()).indexOf("") + inicio);
    }

    private static List<String> comoCsv(List<Map<String, Object>> itens) {
        List<String> linhas = new ArrayList<>();
        for (Map<String, Object> item : itens) {
            linhas.add("\"" + item.get("nome") + "\";" + item.get("quantidade") + ";"
                    + ((String) item.get("valor")).replace('.', ','));
        }
        return linhas;
    }

    @Test
    void rotaDetalheECsvComAMesmaRelacaoNaMesmaOrdem() {
        Long dia = diaEncerradoComPedidos();

        List<Map<String, Object>> itens = itensDaRota(dia);
        Map<?, ?> detalhe = detalhe(dia);

        assertEquals(List.of(
                linha("Marmita grande", 2, "56.00"),
                linha("Marmita pequena", 1, "20.00"),
                linha("Refrigerante lata", 1, "6.00"),
                linha("Suco natural", 1, "8.00")), itens);
        assertEquals(Map.of("quantidade", 5, "valor", "90.00"), totalDaRota(dia));
        assertEquals(itens, detalhe.get("itensVendidos"));
        assertEquals(totalDaRota(dia), detalhe.get("itensVendidosTotal"));
        assertEquals(comoCsv(itens), blocoDoCsv(dia));
    }

    @Test
    void totalIgualASomaDasVendasDosPedidosNaoCancelados() {
        Long dia = diaEncerradoComPedidos();

        BigDecimal vendas = jdbc.queryForObject("""
                SELECT SUM(l.valor) FROM lancamento l
                  JOIN pedido p ON p.lancamento_id = l.id
                 WHERE p.dia_id = ? AND l.estornado_em IS NULL
                """, BigDecimal.class, dia);

        assertEquals(0, vendas.compareTo(new BigDecimal((String) totalDaRota(dia).get("valor"))));
    }

    @Test
    void mudarONomeEOPrecoNoCardapioNaoMudaNenhumaDasTres() {
        Long dia = diaEncerradoComPedidos();
        List<Map<String, Object>> itensAntes = itensDaRota(dia);
        Map<?, ?> totalAntes = totalDaRota(dia);
        Map<?, ?> detalheAntes = detalhe(dia);
        List<String> csvAntes = blocoDoCsv(dia);

        jdbc.update("UPDATE item_cardapio SET nome = 'Marmita família', preco = 45.00 WHERE id = ?", marmitaGrande);

        assertEquals(itensAntes, itensDaRota(dia));
        assertEquals(totalAntes, totalDaRota(dia));
        assertEquals(detalheAntes.get("itensVendidos"), detalhe(dia).get("itensVendidos"));
        assertEquals(detalheAntes.get("itensVendidosTotal"), detalhe(dia).get("itensVendidosTotal"));
        assertEquals(csvAntes, blocoDoCsv(dia));
    }
}
