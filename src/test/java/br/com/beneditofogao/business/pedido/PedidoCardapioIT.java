package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.com.beneditofogao.business.dia.DiaMensagens;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Cenário 11 do guia rápido: o cardápio mudou durante a montagem. */
class PedidoCardapioIT extends PedidoIntegrationTestBase {

    private static final String INDISPONIVEL = "[itens] Um item escolhido não está mais disponível no cardápio.";

    @Test
    void itemInativoRecusaSemGravar() {
        Long dia = diaAtual();
        List<Map<String, Object>> antes = fotografia();

        assertRecusaCampo(registrarComErro(dia, pedidoPix("Maria", "26.00",
                item(marmitaPequena, 1), item(pratoAntigo, 1))), INDISPONIVEL);

        jdbc.update("UPDATE item_cardapio SET ativo = false WHERE id = ?", sucoNatural);
        assertRecusaCampo(registrarComErro(dia, pedidoPix("Maria", "8.00", item(sucoNatural, 1))), INDISPONIVEL);
        assertEquals(antes, fotografia());
    }

    @Test
    void itemInexistenteRecusaSemGravar() {
        Long dia = diaAtual();
        List<Map<String, Object>> antes = fotografia();

        assertRecusaCampo(registrarComErro(dia, pedidoPix("Maria", "8.00", item(sucoNatural + 1000, 1))),
                INDISPONIVEL);
        assertRecusaCampo(registrarComErro(dia, pedidoPix("Maria", "8.00", item(0, 1))), INDISPONIVEL);
        assertEquals(antes, fotografia());
    }

    @Test
    void precoAlteradoRecusaNoFormatoApiResponseSemGravarEORegistroDeNovoPassa() {
        Long dia = diaAtual();
        List<Map<String, Object>> antes = fotografia();
        jdbc.update("UPDATE item_cardapio SET preco = 22.00 WHERE id = ?", marmitaPequena);

        assertRecusaNegocio(registrarComErro(dia, pedidoPix("Maria", "20.00", item(marmitaPequena, 1))), 422,
                MensagensPedido.PRECO_ALTERADO);
        assertEquals(antes, fotografia());

        PedidoDTO pedido = registrar(dia, pedidoPix("Maria", "22.00", item(marmitaPequena, 1))).getBody();
        assertEquals("22.00", pedido.getTotal());
        assertEquals("22.00", pedido.getItens().get(0).getPrecoUnitario());
    }

    @Test
    void dinheiroComRecebidoValidoParaOTotalAntigoTambemERecusadoPeloPreco() {
        Long dia = diaAtual();
        List<Map<String, Object>> antes = fotografia();
        jdbc.update("UPDATE item_cardapio SET preco = 22.00 WHERE id = ?", marmitaPequena);

        assertRecusaNegocio(registrarComErro(dia, pedidoDinheiro("Maria", "20.00", "20.00",
                item(marmitaPequena, 1))), 422, MensagensPedido.PRECO_ALTERADO);
        assertEquals(antes, fotografia());
    }

    @Test
    void itemIndisponivelNumDiaEncerradoRespondeARecusaDoDia() {
        Long dia = diaAtual();
        registrar(dia, pedidoPix("Ana", "8.00", item(sucoNatural, 1)));
        assertEquals(200, encerrar(dia).getStatusCode().value());
        List<Map<String, Object>> antes = fotografia();

        assertRecusaNegocio(registrarComErro(dia, pedidoPix("Bia", "18.00", item(pratoAntigo, 1))), 422,
                DiaMensagens.DIA_ENCERRADO);
        assertEquals(antes, fotografia());
    }
}
