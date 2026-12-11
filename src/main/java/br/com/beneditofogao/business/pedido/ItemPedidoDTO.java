package br.com.beneditofogao.business.pedido;

/** Item do pedido na resposta, com o nome e o preço gravados e o subtotal calculado. */
public class ItemPedidoDTO {

    private Long itemCardapioId;
    private String nome;
    private String precoUnitario;
    private Integer quantidade;
    private String subtotal;

    public Long getItemCardapioId() { return itemCardapioId; }
    public void setItemCardapioId(Long itemCardapioId) { this.itemCardapioId = itemCardapioId; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getPrecoUnitario() { return precoUnitario; }
    public void setPrecoUnitario(String precoUnitario) { this.precoUnitario = precoUnitario; }
    public Integer getQuantidade() { return quantidade; }
    public void setQuantidade(Integer quantidade) { this.quantidade = quantidade; }
    public String getSubtotal() { return subtotal; }
    public void setSubtotal(String subtotal) { this.subtotal = subtotal; }
}
