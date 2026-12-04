package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

/** Cenários 4 a 8 do guia rápido, nos passos de API. */
class PedidoControllerIT extends PedidoIntegrationTestBase {

    @Autowired
    private IPedidoRepository pedidoRepository;

    @Test
    void registraEmDinheiroComTodosOsCamposDaRespostaEAVendaLigada() {
        Long dia = diaAtual();

        ResponseEntity<PedidoDTO> resposta = registrar(dia, pedidoDoContrato());

        assertEquals(201, resposta.getStatusCode().value());
        PedidoDTO pedido = resposta.getBody();
        assertNotNull(pedido.getId());
        assertEquals(dia, pedido.getDiaId());
        assertEquals(1, pedido.getNumero());
        assertNotNull(OffsetDateTime.parse(pedido.getRegistradoEm()));
        assertEquals("Maria", pedido.getCliente());
        assertEquals("91988887777", pedido.getTelefone());
        assertEquals("sem pimenta", pedido.getObservacao());
        assertEquals("WHATSAPP_BALCAO", pedido.getCanal());
        assertEquals("DINHEIRO", pedido.getFormaPagamento());
        assertEquals("64.00", pedido.getTotal());
        assertEquals("100.00", pedido.getValorRecebido());
        assertEquals("36.00", pedido.getTroco());
        assertNotNull(pedido.getLancamentoId());
        assertFalse(pedido.isCancelado());
        assertNull(pedido.getCanceladoEm());
        assertEquals(2, pedido.getItens().size());
        ItemPedidoDTO marmita = pedido.getItens().get(0);
        assertEquals(marmitaGrande, marmita.getItemCardapioId());
        assertEquals("Marmita grande", marmita.getNome());
        assertEquals("28.00", marmita.getPrecoUnitario());
        assertEquals(2, marmita.getQuantidade());
        assertEquals("56.00", marmita.getSubtotal());
        ItemPedidoDTO suco = pedido.getItens().get(1);
        assertEquals(sucoNatural, suco.getItemCardapioId());
        assertEquals("Suco natural", suco.getNome());
        assertEquals("8.00", suco.getPrecoUnitario());
        assertEquals(1, suco.getQuantidade());
        assertEquals("8.00", suco.getSubtotal());
        BigDecimal soma = pedido.getItens().stream()
                .map(i -> new BigDecimal(i.getSubtotal()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(new BigDecimal(pedido.getTotal()), soma);

        Map<String, Object> venda = venda(pedido.getLancamentoId());
        assertEquals("VENDA", venda.get("tipo"));
        assertEquals("64.00", venda.get("valor"));
        assertEquals("WHATSAPP_BALCAO", venda.get("canal"));
        assertEquals("DINHEIRO", venda.get("forma_pagamento"));
        assertEquals("100.00", venda.get("valor_recebido"));
        assertEquals("36.00", venda.get("troco"));
        assertEquals("Pedido 1, Maria", venda.get("descricao"));
        assertEquals("PEDIDO", venda.get("origem"));
        assertNull(venda.get("categoria"));
        assertNull(venda.get("origem_recurso"));
        assertEquals(dia, ((Number) venda.get("dia_id")).longValue());

        Map<String, Object> linha = jdbc.queryForMap(
                "SELECT p.registrado_em = l.registrado_em AS mesmo_horario FROM pedido p "
                        + "JOIN lancamento l ON l.id = p.lancamento_id WHERE p.id = ?", pedido.getId());
        assertEquals(Boolean.TRUE, linha.get("mesmo_horario"));
    }

    @Test
    void respostaTrazOsCamposDoContratoENadaAMais() {
        Long dia = diaAtual();

        ResponseEntity<Map> resposta = restTemplate.postForEntity(url(pedidos(dia)), json(pedidoDoContrato()),
                Map.class);

        assertEquals(201, resposta.getStatusCode().value());
        assertEquals(Set.of("id", "diaId", "numero", "registradoEm", "cliente", "telefone", "observacao", "canal",
                "formaPagamento", "total", "valorRecebido", "troco", "lancamentoId", "cancelado", "canceladoEm",
                "itens"), Set.copyOf(resposta.getBody().keySet()));
        assertEquals(Boolean.FALSE, resposta.getBody().get("cancelado"));
        assertTrue(resposta.getBody().containsKey("canceladoEm"));
        assertNull(resposta.getBody().get("canceladoEm"));
        Map<?, ?> item = (Map<?, ?>) ((List<?>) resposta.getBody().get("itens")).get(0);
        assertEquals(Set.of("itemCardapioId", "nome", "precoUnitario", "quantidade", "subtotal"),
                Set.copyOf(item.keySet()));
    }

    @Test
    void registraEmPixSemValorRecebidoNemTroco() {
        Long dia = diaAtual();

        PedidoDTO pedido = registrar(dia, pedidoPix("Maria", "56.00", item(marmitaGrande, 2))).getBody();

        assertEquals(1, pedido.getNumero());
        assertEquals("56.00", pedido.getTotal());
        assertEquals("28.00", pedido.getItens().get(0).getPrecoUnitario());
        assertEquals("56.00", pedido.getItens().get(0).getSubtotal());
        assertNull(pedido.getValorRecebido());
        assertNull(pedido.getTroco());
        assertNull(pedido.getTelefone());
        assertNull(pedido.getObservacao());
        Map<String, Object> venda = venda(pedido.getLancamentoId());
        assertEquals("PEDIDO", venda.get("origem"));
        assertEquals("Pedido 1, Maria", venda.get("descricao"));
        assertEquals("IFOOD", venda.get("canal"));
        assertEquals("PIX", venda.get("forma_pagamento"));
        assertNull(venda.get("valor_recebido"));
        assertNull(venda.get("troco"));
    }

    @Test
    void dinheiroComValorExatoTemTrocoZero() {
        Long dia = diaAtual();

        PedidoDTO pedido = registrar(dia, pedidoDinheiro("Paulo", "64.00", "64.00",
                item(marmitaGrande, 2), item(sucoNatural, 1))).getBody();

        assertEquals("64.00", pedido.getValorRecebido());
        assertEquals("0.00", pedido.getTroco());
        assertEquals("0.00", venda(pedido.getLancamentoId()).get("troco"));
    }

    @Test
    void telefoneEObservacaoAparadosENulosQuandoAusentes() {
        Long dia = diaAtual();
        Map<String, Object> comDados = pedidoPix("  Ana  ", "8.00", item(sucoNatural, 1));
        comDados.put("telefone", " 91988887777 ");
        comDados.put("observacao", "  sem pimenta  ");
        Map<String, Object> semDados = pedidoPix("Bia", "8.00", item(sucoNatural, 1));
        semDados.put("telefone", "   ");
        semDados.put("observacao", "");

        PedidoDTO primeiro = registrar(dia, comDados).getBody();
        PedidoDTO segundo = registrar(dia, semDados).getBody();

        assertEquals("Ana", primeiro.getCliente());
        assertEquals("91988887777", primeiro.getTelefone());
        assertEquals("sem pimenta", primeiro.getObservacao());
        assertEquals("Pedido 1, Ana", venda(primeiro.getLancamentoId()).get("descricao"));
        assertNull(segundo.getTelefone());
        assertNull(segundo.getObservacao());
        Map<String, Object> linha = jdbc.queryForMap("SELECT telefone, observacao FROM pedido WHERE id = ?",
                segundo.getId());
        assertNull(linha.get("telefone"));
        assertNull(linha.get("observacao"));
    }

    @Test
    void identificadorEQuantidadeComoTextoOuNumeroSaoAceitos() {
        Long dia = diaAtual();

        PedidoDTO pedido = registrar(dia, pedidoPix("Caio", "64.00",
                item(String.valueOf(marmitaGrande), "2"), item("00" + sucoNatural, 1))).getBody();

        assertEquals(2, pedido.getItens().get(0).getQuantidade());
        assertEquals(sucoNatural, pedido.getItens().get(1).getItemCardapioId());
    }

    @Test
    void totalSemCasasDecimaisEIgualAoRecalculado() {
        Long dia = diaAtual();

        ResponseEntity<PedidoDTO> resposta = registrar(dia, pedidoDinheiro("Duda", "64", "100",
                item(marmitaGrande, 2), item(sucoNatural, 1)));

        assertEquals(201, resposta.getStatusCode().value());
        assertEquals("64.00", resposta.getBody().getTotal());
        assertEquals("36.00", resposta.getBody().getTroco());
    }

    @Test
    void camposDesconhecidosSaoIgnorados() {
        Long dia = diaAtual();
        Map<String, Object> corpo = pedidoPix("Eva", "8.00", item(sucoNatural, 1));
        corpo.put("numero", 99);
        corpo.put("troco", "50.00");
        corpo.put("origem", "MANUAL");
        corpo.put("precoUnitario", "1.00");

        PedidoDTO pedido = registrar(dia, corpo).getBody();

        assertEquals(1, pedido.getNumero());
        assertNull(pedido.getTroco());
        assertEquals("PEDIDO", venda(pedido.getLancamentoId()).get("origem"));
    }

    @Test
    void precoENomeGravadosNaoMudamQuandoOCardapioMuda() {
        Long dia = diaAtual();
        PedidoDTO pedido = registrar(dia, pedidoPix("Maria", "28.00", item(marmitaGrande, 1))).getBody();

        jdbc.update("UPDATE item_cardapio SET nome = 'Marmita G', preco = 30.00 WHERE id = ?", marmitaGrande);

        Map<String, Object> linha = jdbc.queryForMap(
                "SELECT nome, preco_unitario::text AS preco FROM item_pedido WHERE pedido_id = ?", pedido.getId());
        assertEquals("Marmita grande", linha.get("nome"));
        assertEquals("28.00", linha.get("preco"));
        assertEquals("28.00", venda(pedido.getLancamentoId()).get("valor"));

        PedidoDTO novo = registrar(dia, pedidoPix("Bia", "30.00", item(marmitaGrande, 1))).getBody();
        assertEquals("Marmita G", novo.getItens().get(0).getNome());
        assertEquals("30.00", novo.getItens().get(0).getPrecoUnitario());
    }

    @Test
    void oPedidoPersisteELidoDeNovoPeloRepositorio() {
        Long dia = diaAtual();
        PedidoDTO registrado = registrar(dia, pedidoDoContrato()).getBody();

        PedidoModel lido = pedidoRepository.buscarPorId(registrado.getId()).orElseThrow();

        assertEquals(dia, lido.getDiaId());
        assertEquals(1, lido.getNumero());
        assertEquals(registrado.getLancamentoId(), lido.getLancamentoId());
        assertEquals("Maria", lido.getCliente());
        assertEquals("91988887777", lido.getTelefone());
        assertEquals("sem pimenta", lido.getObservacao());
        assertEquals(OffsetDateTime.parse(registrado.getRegistradoEm()), lido.getRegistradoEm());
        assertTrue(lido.isAtivo());
        assertEquals(2, lido.getItens().size());
        assertEquals(1, lido.getItens().get(0).getPosicao());
        assertEquals("Marmita grande", lido.getItens().get(0).getNome());
        assertEquals(new BigDecimal("28.00"), lido.getItens().get(0).getPrecoUnitario());
        assertEquals(2, lido.getItens().get(0).getQuantidade());
        assertEquals(2, lido.getItens().get(1).getPosicao());
        assertEquals("Suco natural", lido.getItens().get(1).getNome());
        assertFalse(pedidoRepository.buscarPorId(registrado.getId() + 1000).isPresent());
    }
}
