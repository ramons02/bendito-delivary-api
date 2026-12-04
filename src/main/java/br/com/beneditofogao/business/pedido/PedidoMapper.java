package br.com.beneditofogao.business.pedido;

import br.com.beneditofogao.business.lancamento.LancamentoDTO;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/**
 * Monta a resposta do pedido a partir do pedido gravado, dos itens e da venda ligada,
 * que é a única fonte de canal, forma de pagamento, total, valor recebido e troco.
 */
@Component
public class PedidoMapper {

    public PedidoDTO toDto(PedidoModel pedido, LancamentoDTO venda) {
        PedidoDTO dto = new PedidoDTO();
        dto.setId(pedido.getId());
        dto.setDiaId(pedido.getDiaId());
        dto.setNumero(pedido.getNumero());
        dto.setRegistradoEm(dataHora(pedido.getRegistradoEm()));
        dto.setCliente(pedido.getCliente());
        dto.setTelefone(pedido.getTelefone());
        dto.setObservacao(pedido.getObservacao());
        dto.setCanal(venda.getCanal());
        dto.setFormaPagamento(venda.getFormaPagamento());
        dto.setTotal(venda.getValor());
        dto.setValorRecebido(venda.getValorRecebido());
        dto.setTroco(venda.getTroco());
        dto.setLancamentoId(pedido.getLancamentoId());
        dto.setItens(pedido.getItens().stream().map(this::toDto).toList());
        return dto;
    }

    public ItemPedidoDTO toDto(ItemPedidoModel item) {
        ItemPedidoDTO dto = new ItemPedidoDTO();
        dto.setItemCardapioId(item.getItemCardapioId());
        dto.setNome(item.getNome());
        dto.setPrecoUnitario(valor(item.getPrecoUnitario()));
        dto.setQuantidade(item.getQuantidade());
        dto.setSubtotal(valor(item.subtotal()));
        return dto;
    }

    private String dataHora(OffsetDateTime momento) {
        return momento == null
                ? null
                : momento.withNano(0).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    private String valor(BigDecimal valor) {
        return valor == null ? null : valor.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
