package br.com.beneditofogao.business.pedido;

import jakarta.persistence.Column;
import java.math.BigDecimal;

/**
 * Item de um pedido, com o nome e o preço do cardápio no momento do registro. Só existe
 * dentro do pedido e não tem rota própria.
 */
public class ItemPedidoModel {

    @Column(name = "id")
    private Long id;

    @Column(name = "pedido_id")
    private Long pedidoId;

    @Column(name = "posicao")
    private Integer posicao;

    @Column(name = "item_cardapio_id")
    private Long itemCardapioId;

    @Column(name = "nome")
    private String nome;

    @Column(name = "preco_unitario")
    private BigDecimal precoUnitario;

    @Column(name = "quantidade")
    private Integer quantidade;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPedidoId() { return pedidoId; }
    public void setPedidoId(Long pedidoId) { this.pedidoId = pedidoId; }
    public Integer getPosicao() { return posicao; }
    public void setPosicao(Integer posicao) { this.posicao = posicao; }
    public Long getItemCardapioId() { return itemCardapioId; }
    public void setItemCardapioId(Long itemCardapioId) { this.itemCardapioId = itemCardapioId; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public BigDecimal getPrecoUnitario() { return precoUnitario; }
    public void setPrecoUnitario(BigDecimal precoUnitario) { this.precoUnitario = precoUnitario; }
    public Integer getQuantidade() { return quantidade; }
    public void setQuantidade(Integer quantidade) { this.quantidade = quantidade; }

    /** Preço vezes quantidade, com duas casas. */
    public BigDecimal subtotal() {
        return precoUnitario.multiply(BigDecimal.valueOf(quantidade));
    }
}
