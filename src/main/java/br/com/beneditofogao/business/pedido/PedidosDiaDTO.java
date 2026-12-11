package br.com.beneditofogao.business.pedido;

import java.util.List;

/**
 * Pedidos de um dia, do mais recente para o mais antigo, com o estado do dia lido na
 * mesma transação. Cada item é o pedido completo, com o cancelado da venda ligada.
 */
public class PedidosDiaDTO {

    private Long diaId;
    private String estado;
    private List<PedidoDTO> itens;

    public PedidosDiaDTO() {
    }

    public PedidosDiaDTO(Long diaId, String estado, List<PedidoDTO> itens) {
        this.diaId = diaId;
        this.estado = estado;
        this.itens = itens;
    }

    public Long getDiaId() { return diaId; }
    public void setDiaId(Long diaId) { this.diaId = diaId; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public List<PedidoDTO> getItens() { return itens; }
    public void setItens(List<PedidoDTO> itens) { this.itens = itens; }
}
