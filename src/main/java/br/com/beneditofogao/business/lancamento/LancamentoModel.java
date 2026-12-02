package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.core.domains.BaseModel;
import jakarta.persistence.Column;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public class LancamentoModel extends BaseModel {

    @Column(name = "dia_id")
    private Long diaId;

    @Column(name = "tipo")
    private LancamentoTipo tipo;

    @Column(name = "valor")
    private BigDecimal valor;

    @Column(name = "canal")
    private CanalVenda canal;

    @Column(name = "forma_pagamento")
    private FormaPagamento formaPagamento;

    @Column(name = "valor_recebido")
    private BigDecimal valorRecebido;

    @Column(name = "troco")
    private BigDecimal troco;

    @Column(name = "categoria")
    private CategoriaSaida categoria;

    @Column(name = "origem_recurso")
    private OrigemRecurso origemRecurso;

    @Column(name = "descricao")
    private String descricao;

    @Column(name = "origem")
    private OrigemLancamento origem;

    @Column(name = "registrado_em")
    private OffsetDateTime registradoEm;

    @Column(name = "estornado_em")
    private OffsetDateTime estornadoEm;

    public Long getDiaId() { return diaId; }
    public void setDiaId(Long diaId) { this.diaId = diaId; }
    public LancamentoTipo getTipo() { return tipo; }
    public void setTipo(LancamentoTipo tipo) { this.tipo = tipo; }
    public BigDecimal getValor() { return valor; }
    public void setValor(BigDecimal valor) { this.valor = valor; }
    public CanalVenda getCanal() { return canal; }
    public void setCanal(CanalVenda canal) { this.canal = canal; }
    public FormaPagamento getFormaPagamento() { return formaPagamento; }
    public void setFormaPagamento(FormaPagamento formaPagamento) { this.formaPagamento = formaPagamento; }
    public BigDecimal getValorRecebido() { return valorRecebido; }
    public void setValorRecebido(BigDecimal valorRecebido) { this.valorRecebido = valorRecebido; }
    public BigDecimal getTroco() { return troco; }
    public void setTroco(BigDecimal troco) { this.troco = troco; }
    public CategoriaSaida getCategoria() { return categoria; }
    public void setCategoria(CategoriaSaida categoria) { this.categoria = categoria; }
    public OrigemRecurso getOrigemRecurso() { return origemRecurso; }
    public void setOrigemRecurso(OrigemRecurso origemRecurso) { this.origemRecurso = origemRecurso; }
    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }
    public OrigemLancamento getOrigem() { return origem; }
    public void setOrigem(OrigemLancamento origem) { this.origem = origem; }
    public OffsetDateTime getRegistradoEm() { return registradoEm; }
    public void setRegistradoEm(OffsetDateTime registradoEm) { this.registradoEm = registradoEm; }
    public OffsetDateTime getEstornadoEm() { return estornadoEm; }
    public void setEstornadoEm(OffsetDateTime estornadoEm) { this.estornadoEm = estornadoEm; }
}
