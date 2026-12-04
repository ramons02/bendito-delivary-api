package br.com.beneditofogao.business.pedido;

import java.util.List;

/**
 * Corpo do registro do pedido. Todos os campos viajam como texto, para que um formato
 * inválido seja recusado com o campo indicado e não com a resposta genérica de erro
 * interno. A tela não envia número, horário, preço dos itens, troco nem origem.
 */
public class PedidoEntradaDTO {

    private String cliente;
    private String telefone;
    private String observacao;
    private String canal;
    private String formaPagamento;
    private String valorRecebido;
    private String total;
    private List<ItemPedidoEntradaDTO> itens;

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
    public String getValorRecebido() { return valorRecebido; }
    public void setValorRecebido(String valorRecebido) { this.valorRecebido = valorRecebido; }
    public String getTotal() { return total; }
    public void setTotal(String total) { this.total = total; }
    public List<ItemPedidoEntradaDTO> getItens() { return itens; }
    public void setItens(List<ItemPedidoEntradaDTO> itens) { this.itens = itens; }
}
