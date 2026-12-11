package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import br.com.beneditofogao.business.dia.FormaPagamentoTotalDTO;
import br.com.beneditofogao.business.dia.ResumoDiaDTO;
import br.com.beneditofogao.business.lancamento.LancamentoDTO;
import br.com.beneditofogao.business.lancamento.MovimentacoesDiaDTO;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A venda do pedido entra na listagem e no resumo do dia como qualquer venda. */
class PedidoIntegracaoCaixaIT extends PedidoIntegrationTestBase {

    @Test
    void asVendasDosPedidosEntramNaListagemENoResumo() {
        Long dia = diaAtual();
        PedidoDTO dinheiro = registrar(dia, pedidoDoContrato()).getBody();
        PedidoDTO pix = registrar(dia, pedidoPix("Paulo", "56.00", item(marmitaGrande, 2))).getBody();

        MovimentacoesDiaDTO movimentacoes = restTemplate
                .getForEntity(url("/api/v1/dias/" + dia + "/lancamentos"), MovimentacoesDiaDTO.class).getBody();
        List<LancamentoDTO> itens = movimentacoes.getItens();
        assertEquals(2, itens.size());
        // Do mais recente para o mais antigo.
        LancamentoDTO vendaPix = itens.get(0);
        LancamentoDTO vendaDinheiro = itens.get(1);
        assertEquals(pix.getLancamentoId(), vendaPix.getId());
        assertEquals("PEDIDO", vendaPix.getOrigem());
        assertEquals("Pedido 2, Paulo", vendaPix.getDescricao());
        assertEquals("56.00", vendaPix.getValor());
        assertEquals("IFOOD", vendaPix.getCanal());
        assertEquals("PIX", vendaPix.getFormaPagamento());
        assertFalse(vendaPix.isEstornado());
        assertEquals(dinheiro.getLancamentoId(), vendaDinheiro.getId());
        assertEquals("PEDIDO", vendaDinheiro.getOrigem());
        assertEquals("Pedido 1, Maria", vendaDinheiro.getDescricao());
        assertEquals("64.00", vendaDinheiro.getValor());
        assertEquals("100.00", vendaDinheiro.getValorRecebido());
        assertEquals("36.00", vendaDinheiro.getTroco());
        assertEquals(dinheiro.getRegistradoEm(), vendaDinheiro.getRegistradoEm());

        ResumoDiaDTO resumo = restTemplate
                .getForEntity(url("/api/v1/dias/" + dia + "/resumo"), ResumoDiaDTO.class).getBody();
        // Só o valor da venda entra: o valor recebido (100) e o troco (36) ficam fora.
        assertEquals("64.00", resumo.vendasEmDinheiro());
        assertEquals("64.00", resumo.dinheiroEmGaveta());
        assertEquals("56.00", resumo.recebimentosDigitais());
        assertEquals("120.00", resumo.totalEntradas());
        assertEquals("120.00", resumo.resultado());
        assertEquals("56.00", resumo.porFormaPagamento().stream()
                .filter(f -> f.formaPagamento().equals("PIX"))
                .map(FormaPagamentoTotalDTO::total)
                .findFirst().orElseThrow());
    }
}
