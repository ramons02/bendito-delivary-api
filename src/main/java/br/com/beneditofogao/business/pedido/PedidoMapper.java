package br.com.beneditofogao.business.pedido;

import br.com.beneditofogao.business.dia.DiaModel;
import br.com.beneditofogao.business.lancamento.LancamentoDTO;
import br.com.beneditofogao.business.lancamento.LancamentoModel;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Monta a resposta do pedido a partir do pedido gravado, dos itens e da venda ligada,
 * que é a única fonte de canal, forma de pagamento, total, valor recebido, troco e do
 * cancelado: {@code cancelado} é verdadeiro quando a venda está estornada, e
 * {@code canceladoEm} é o momento do estorno.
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
        dto.setCancelado(venda.getEstornadoEm() != null);
        dto.setCanceladoEm(venda.getEstornadoEm());
        dto.setItens(pedido.getItens().stream().map(this::toDto).toList());
        return dto;
    }

    /**
     * Mesma resposta a partir da venda ligada lida do banco, com o estorno dela no fuso
     * do restaurante, como a leitura do lançamento.
     */
    public PedidoDTO toDto(PedidoModel pedido, LancamentoModel venda) {
        LancamentoDTO dados = new LancamentoDTO();
        dados.setCanal(venda.getCanal() == null ? null : venda.getCanal().name());
        dados.setFormaPagamento(venda.getFormaPagamento() == null ? null : venda.getFormaPagamento().name());
        dados.setValor(valor(venda.getValor()));
        dados.setValorRecebido(valor(venda.getValorRecebido()));
        dados.setTroco(valor(venda.getTroco()));
        dados.setEstornado(venda.getEstornadoEm() != null);
        dados.setEstornadoEm(dataHora(venda.getEstornadoEm()));
        return toDto(pedido, dados);
    }

    /**
     * Lista do dia: cada pedido recebe os itens dele, na ordem da posição, e a situação
     * da venda ligada lida pela junção, pela mesma regra da leitura de um pedido.
     */
    public PedidosDiaDTO toDto(DiaModel dia, List<IPedidoRepository.PedidoComVenda> pedidos,
                               List<ItemPedidoModel> itens) {
        Map<Long, List<ItemPedidoModel>> itensPorPedido = itens.stream()
                .collect(Collectors.groupingBy(ItemPedidoModel::getPedidoId));
        List<PedidoDTO> lista = pedidos.stream()
                .map(linha -> {
                    PedidoModel pedido = linha.pedido();
                    pedido.setItens(itensPorPedido.getOrDefault(pedido.getId(), List.of()));
                    return toDto(pedido, linha.venda());
                })
                .toList();
        return new PedidosDiaDTO(dia.getId(), dia.getEstado() == null ? null : dia.getEstado().name(), lista);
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
