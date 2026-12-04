package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import br.com.beneditofogao.business.dia.DiaMensagens;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.ResponseEntity;

/**
 * Ponta a ponta da relação de itens vendidos com PostgreSQL real, com os pedidos
 * registrados pela rota do pedido: soma por nome gravado, venda sem pedido fora, ordem,
 * preço e nome gravados, dia sem pedidos, dia iniciado ontem, recusas e somente leitura.
 */
class ItensVendidosControllerIT extends PedidoIntegrationTestBase {

    private Long agua;

    private Long registrarOk(Long diaId, Map<String, Object> corpo) {
        ResponseEntity<PedidoDTO> resposta = registrar(diaId, corpo);
        assertEquals(201, resposta.getStatusCode().value(), String.valueOf(resposta.getBody()));
        return resposta.getBody().getId();
    }

    @Test
    void somaPorNomeSemAVendaSemPedido() {
        Long dia = diaAtual();
        registrarOk(dia, pedidoPix("Ana", "64.00", item(marmitaGrande, 2), item(sucoNatural, 1)));
        registrarOk(dia, pedidoPix("Bia", "28.00", item(marmitaGrande, 1)));
        assertEquals(201, vendaSemPedido(dia, "30.00").getStatusCode().value());

        assertRelacao(dia, itensVendidos(dia), 4, "92.00", List.of(
                linha("Marmita grande", 3, "84.00"),
                linha("Suco natural", 1, "8.00")));
    }

    @Test
    void ordemPelaQuantidadeEEmpatePeloNome() {
        agua = inserirItem("Água", "4.00", true);
        Long dia = diaAtual();
        registrarOk(dia, pedidoPix("Ana", "12.00", item(sucoNatural, 1), item(agua, 1)));
        registrarOk(dia, pedidoPix("Bia", "40.00", item(marmitaPequena, 2)));

        assertRelacao(dia, itensVendidos(dia), 4, "52.00", List.of(
                linha("Marmita pequena", 2, "40.00"),
                linha("Água", 1, "4.00"),
                linha("Suco natural", 1, "8.00")));
    }

    @Test
    void precoENomeGravadosNoPedido() {
        Long dia = diaAtual();
        registrarOk(dia, pedidoPix("Ana", "28.00", item(marmitaGrande, 1)));
        jdbc.update("UPDATE item_cardapio SET preco = 30.00 WHERE id = ?", marmitaGrande);
        registrarOk(dia, pedidoPix("Bia", "30.00", item(marmitaGrande, 1)));
        registrarOk(dia, pedidoPix("Caio", "8.00", item(sucoNatural, 1)));
        jdbc.update("UPDATE item_cardapio SET nome = 'Suco da casa' WHERE id = ?", sucoNatural);
        registrarOk(dia, pedidoPix("Davi", "8.00", item(sucoNatural, 1)));
        jdbc.update("UPDATE item_cardapio SET ativo = false WHERE id = ?", marmitaGrande);

        assertRelacao(dia, itensVendidos(dia), 4, "74.00", List.of(
                linha("Marmita grande", 2, "58.00"),
                linha("Suco da casa", 1, "8.00"),
                linha("Suco natural", 1, "8.00")));
    }

    @Test
    void diaSemPedidosTemARelacaoVaziaEZerada() {
        Long dia = diaAtual();
        assertEquals(201, vendaSemPedido(dia, "30.00").getStatusCode().value());

        assertRelacao(dia, itensVendidos(dia), 0, "0.00", List.of());
    }

    @Test
    void diaIniciadoOntemEAindaEmAndamentoTemOsPedidosDele() {
        Long ontem = jdbc.queryForObject("""
                INSERT INTO dia (data_inicio, hora_inicio, estado, data_hora_criacao, ativo)
                VALUES (CURRENT_DATE - 1, '08:00', 'EM_ANDAMENTO', now(), true)
                RETURNING id
                """, Long.class);
        registrarOk(ontem, pedidoPix("Ana", "56.00", item(marmitaGrande, 2)));

        assertRelacao(ontem, itensVendidos(ontem), 2, "56.00", List.of(linha("Marmita grande", 2, "56.00")));
    }

    @Test
    void diaEncerradoComPedidosResponde200ComARelacaoDele() {
        Long dia = diaAtual();
        registrarOk(dia, pedidoPix("Ana", "64.00", item(marmitaGrande, 2), item(sucoNatural, 1)));
        assertEquals(200, encerrar(dia).getStatusCode().value());
        Long novo = diaAtual();
        registrarOk(novo, pedidoPix("Bia", "20.00", item(marmitaPequena, 1)));

        assertRelacao(dia, itensVendidos(dia), 3, "64.00", List.of(
                linha("Marmita grande", 2, "56.00"),
                linha("Suco natural", 1, "8.00")));
        assertRelacao(novo, itensVendidos(novo), 1, "20.00", List.of(linha("Marmita pequena", 1, "20.00")));
    }

    @Test
    void zerosAEsquerdaLeemOMesmoDia() {
        Long dia = diaAtual();
        registrarOk(dia, pedidoPix("Ana", "28.00", item(marmitaGrande, 1)));

        assertEquals(itensVendidos(dia).getBody(), itensVendidos("00" + dia).getBody());
        assertRelacao(dia, itensVendidos("0" + dia), 1, "28.00", List.of(linha("Marmita grande", 1, "28.00")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "atual", "+17", "-1", " 17", "١٧", "99999999999999999999"})
    void identificadorInvalidoResponde404SemCriarNada(String diaId) {
        diaAtual();
        List<Map<String, Object>> antes = fotografia();

        assertRecusaNegocio(itensVendidos(diaId), 404, DiaMensagens.DIA_NAO_ENCONTRADO);
        assertEquals(antes, fotografia());
    }

    @Test
    void diaInexistenteResponde404() {
        Long dia = diaAtual();

        assertRecusaNegocio(itensVendidos(dia + 100000), 404, DiaMensagens.DIA_NAO_ENCONTRADO);
    }

    @Test
    void escritaNoCaminhoERecusadaSemMudarNada() throws Exception {
        Long dia = diaAtual();
        Long pedido = registrarOk(dia, pedidoPix("Ana", "28.00", item(marmitaGrande, 1)));
        List<Map<String, Object>> antes = fotografia();

        HttpClient cliente = HttpClient.newHttpClient();
        for (String metodo : List.of("POST", "PUT", "PATCH", "DELETE")) {
            HttpRequest pedidoHttp = HttpRequest.newBuilder(URI.create(url("/api/v1/dias/" + dia + "/itens-vendidos")))
                    .header("Content-Type", "application/json")
                    .header("Cookie", cabecalhoCookieSessao())
                    .method(metodo, HttpRequest.BodyPublishers.ofString("{\"pedidoId\":" + pedido + "}"))
                    .build();
            HttpResponse<String> resposta = cliente.send(pedidoHttp, HttpResponse.BodyHandlers.ofString());
            assertFalse(resposta.statusCode() >= 200 && resposta.statusCode() < 300, metodo);
        }

        assertEquals(antes, fotografia());
        assertRelacao(dia, itensVendidos(dia), 1, "28.00", List.of(linha("Marmita grande", 1, "28.00")));
    }
}
