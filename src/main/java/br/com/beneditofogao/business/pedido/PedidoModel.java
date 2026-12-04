package br.com.beneditofogao.business.pedido;

import br.com.beneditofogao.core.domains.BaseModel;
import jakarta.persistence.Column;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Pedido do dia. Valor, canal, forma de pagamento, valor recebido e troco ficam só na
 * venda ligada, apontada por {@code lancamentoId}.
 */
public class PedidoModel extends BaseModel {

    @Column(name = "dia_id")
    private Long diaId;

    @Column(name = "numero")
    private Integer numero;

    @Column(name = "lancamento_id")
    private Long lancamentoId;

    @Column(name = "cliente")
    private String cliente;

    @Column(name = "telefone")
    private String telefone;

    @Column(name = "observacao")
    private String observacao;

    @Column(name = "registrado_em")
    private OffsetDateTime registradoEm;

    /** Itens do pedido na ordem da posição. Não é coluna: vem de {@code item_pedido}. */
    private List<ItemPedidoModel> itens = new ArrayList<>();

    public Long getDiaId() { return diaId; }
    public void setDiaId(Long diaId) { this.diaId = diaId; }
    public Integer getNumero() { return numero; }
    public void setNumero(Integer numero) { this.numero = numero; }
    public Long getLancamentoId() { return lancamentoId; }
    public void setLancamentoId(Long lancamentoId) { this.lancamentoId = lancamentoId; }
    public String getCliente() { return cliente; }
    public void setCliente(String cliente) { this.cliente = cliente; }
    public String getTelefone() { return telefone; }
    public void setTelefone(String telefone) { this.telefone = telefone; }
    public String getObservacao() { return observacao; }
    public void setObservacao(String observacao) { this.observacao = observacao; }
    public OffsetDateTime getRegistradoEm() { return registradoEm; }
    public void setRegistradoEm(OffsetDateTime registradoEm) { this.registradoEm = registradoEm; }
    public List<ItemPedidoModel> getItens() { return itens; }
    public void setItens(List<ItemPedidoModel> itens) { this.itens = itens; }
}
