package br.com.beneditofogao.business.pedido;

/**
 * Item do corpo do pedido. O identificador e a quantidade são lidos como texto, que
 * aceita número ou texto no JSON, e conferidos pela validação do pedido.
 */
public class ItemPedidoEntradaDTO {

    private String itemCardapioId;
    private String quantidade;

    public ItemPedidoEntradaDTO() {
    }

    public ItemPedidoEntradaDTO(String itemCardapioId, String quantidade) {
        this.itemCardapioId = itemCardapioId;
        this.quantidade = quantidade;
    }

    public String getItemCardapioId() { return itemCardapioId; }
    public void setItemCardapioId(String itemCardapioId) { this.itemCardapioId = itemCardapioId; }
    public String getQuantidade() { return quantidade; }
    public void setQuantidade(String quantidade) { this.quantidade = quantidade; }
}
