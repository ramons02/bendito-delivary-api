package br.com.beneditofogao.business.cardapio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.com.beneditofogao.business.dia.DiaDTO;
import br.com.beneditofogao.business.pedido.IPedidoRepository;
import br.com.beneditofogao.business.pedido.PedidoDTO;
import br.com.beneditofogao.business.pedido.PedidoModel;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

/**
 * Cenário 9 e passo 3 do cenário 11 do guia rápido do cardápio, com o registro de pedido:
 * o preço e o nome gravados no pedido não mudam quando o item é alterado ou inativado.
 */
class ItemCardapioPedidoIT extends ItemCardapioIntegrationTestBase {

    @Autowired
    private IPedidoRepository pedidoRepository;

    private Long dia;

    @BeforeEach
    void abrirDia() {
        limparPedidosECaixa();
        dia = restTemplate.getForEntity(url("/api/v1/dias/atual"), DiaDTO.class).getBody().getId();
    }

    /** Roda antes da limpeza do cardápio da base, que exige os pedidos já apagados. */
    @AfterEach
    void limparPedidosECaixa() {
        jdbc.execute("DELETE FROM item_pedido");
        jdbc.execute("DELETE FROM pedido");
        jdbc.execute("DELETE FROM lancamento");
        jdbc.execute("DELETE FROM dia");
    }

    private ResponseEntity<PedidoDTO> registrarPedido(Long item, int quantidade, String total) {
        Map<String, Object> linha = new LinkedHashMap<>();
        linha.put("itemCardapioId", item);
        linha.put("quantidade", quantidade);
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("cliente", "Maria");
        corpo.put("canal", "IFOOD");
        corpo.put("formaPagamento", "PIX");
        corpo.put("total", total);
        corpo.put("itens", List.of(linha));
        return restTemplate.postForEntity(url("/api/v1/dias/" + dia + "/pedidos"), corpo, PedidoDTO.class);
    }

    @Test
    void precoNovoNaoMudaOPedidoAntigoEValeParaOPedidoNovo() {
        Long marmita = inserir("Marmita grande", "28.00", true);
        PedidoDTO antigo = registrarPedido(marmita, 2, "56.00").getBody();

        ResponseEntity<Map> alteracao = chamar(HttpMethod.PUT, BASE + "/" + marmita, corpo("Marmita grande", "30.00"));
        assertEquals(200, alteracao.getStatusCode().value());

        PedidoModel lido = pedidoRepository.buscarPorId(antigo.getId()).orElseThrow();
        assertEquals(new BigDecimal("28.00"), lido.getItens().get(0).getPrecoUnitario());
        assertEquals("56.00", jdbc.queryForObject(
                "SELECT valor::text FROM lancamento WHERE id = ?", String.class, antigo.getLancamentoId()));

        PedidoDTO novo = registrarPedido(marmita, 2, "60.00").getBody();
        assertEquals("30.00", novo.getItens().get(0).getPrecoUnitario());
        assertEquals("60.00", novo.getTotal());
    }

    @Test
    void pedidoAntigoComItemInativadoContinuaComOItem() {
        Long refrigerante = inserir("Refrigerante lata", "6.00", true);
        PedidoDTO antigo = registrarPedido(refrigerante, 1, "6.00").getBody();

        assertEquals(200, chamar(HttpMethod.PATCH, BASE + "/" + refrigerante + "/inativar", null)
                .getStatusCode().value());

        PedidoModel lido = pedidoRepository.buscarPorId(antigo.getId()).orElseThrow();
        assertEquals(1, lido.getItens().size());
        assertEquals("Refrigerante lata", lido.getItens().get(0).getNome());
        assertEquals(refrigerante, lido.getItens().get(0).getItemCardapioId());
        assertEquals("6.00", jdbc.queryForObject(
                "SELECT valor::text FROM lancamento WHERE id = ?", String.class, antigo.getLancamentoId()));
    }
}
