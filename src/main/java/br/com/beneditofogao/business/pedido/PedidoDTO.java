package br.com.beneditofogao.business.pedido;

import java.util.List;

/**
 * Pedido gravado, como a resposta do registro. Canal, forma de pagamento, total, valor
 * recebido e troco vêm da venda ligada. Os valores são texto decimal com duas casas.
 * {@code cancelado} e {@code canceladoEm} vêm do estorno da venda ligada: o pedido
 * cancelado é o pedido com a venda estornada.
 */
public class PedidoDTO {

    private Long id;
    private Long diaId;
    private Integer numero;
    private String registradoEm;
    private String cliente;
    private String telefone;
    private String observacao;
    private String canal;
    private String formaPagamento;
    private String total;
    private String valorRecebido;
    private String troco;
    private Long lancamentoId;
    private boolean cancelado;
    private String canceladoEm;
    private List<ItemPedidoDTO> itens;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getDiaId() { return diaId; }
    public void setDiaId(Long diaId) { this.diaId = diaId; }
    public Integer getNumero() { return numero; }
    public void setNumero(Integer numero) { this.numero = numero; }
    public String getRegistradoEm() { return registradoEm; }
    public void setRegistradoEm(String registradoEm) { this.registradoEm = registradoEm; }
    public String getCliente() { return cliente; }
    public void setCliente(String cliente) { this.cliente = cliente; }
    public String getTelefone() { return telefone; }
    public void setTelefone(String telefone) { this.telefone = telefone; }
    public String getObservacao() { return observacao; }
    public void setObservacao(String observacao) { this.observacao = observacao; }
    public String getCanal() { return canal; }
    public void setCanal(String canal) { this.canal = canal; }
    public String getFormaPagamento() { return formaPagamento; }
    public void setFormaPagamento(String formaPagamento) { this.formaPagamento = formaPagamento; }
    public String getTotal() { return total; }
    public void setTotal(String total) { this.total = total; }
    public String getValorRecebido() { return valorRecebido; }
    public void setValorRecebido(String valorRecebido) { this.valorRecebido = valorRecebido; }
    public String getTroco() { return troco; }
    public void setTroco(String troco) { this.troco = troco; }
    public Long getLancamentoId() { return lancamentoId; }
    public void setLancamentoId(Long lancamentoId) { this.lancamentoId = lancamentoId; }
    public boolean isCancelado() { return cancelado; }
    public void setCancelado(boolean cancelado) { this.cancelado = cancelado; }
    public String getCanceladoEm() { return canceladoEm; }
    public void setCanceladoEm(String canceladoEm) { this.canceladoEm = canceladoEm; }
    public List<ItemPedidoDTO> getItens() { return itens; }
    public void setItens(List<ItemPedidoDTO> itens) { this.itens = itens; }
}
