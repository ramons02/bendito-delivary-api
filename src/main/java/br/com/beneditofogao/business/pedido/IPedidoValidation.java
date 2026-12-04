package br.com.beneditofogao.business.pedido;

import br.com.beneditofogao.business.lancamento.CanalVenda;
import br.com.beneditofogao.business.lancamento.FormaPagamento;
import java.math.BigDecimal;
import java.util.List;

public interface IPedidoValidation {

    /**
     * Confere o corpo sem acesso ao banco, na ordem do contrato: cliente, telefone, itens,
     * total, canal, forma de pagamento, valor recebido e observação. Recusa o primeiro
     * problema com {@code FieldValidationException} e devolve o pedido já aparado e
     * interpretado.
     */
    PedidoConferido validar(PedidoEntradaDTO entrada);

    /** Pedido com os campos aparados; ausentes valem {@code null}. */
    record PedidoConferido(
            String cliente,
            String telefone,
            List<ItemConferido> itens,
            BigDecimal total,
            CanalVenda canal,
            FormaPagamento formaPagamento,
            BigDecimal valorRecebido,
            String observacao) {
    }

    /** Item do corpo, na ordem em que veio. */
    record ItemConferido(Long itemCardapioId, int quantidade) {
    }
}
