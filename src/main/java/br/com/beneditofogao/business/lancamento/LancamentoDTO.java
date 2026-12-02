package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.core.dtos.BaseDTO;

/**
 * Corpo do registro e resposta da venda. O valor viaja como texto decimal para
 * que um formato inválido seja recusado com o campo indicado, e não com a
 * resposta genérica de erro interno. {@code estornado} e {@code estornadoEm} só
 * existem na resposta: o registro ignora o que vier neles.
 */
public class LancamentoDTO extends BaseDTO {

    private Long diaId;
    private String tipo;
    private String valor;
    private String canal;
    private String formaPagamento;
    private String valorRecebido;
    private String troco;
    private String categoria;
    private String origemRecurso;
    private String descricao;
    private String origem;
    private String registradoEm;
    private boolean estornado;
    private String estornadoEm;

    public Long getDiaId() { return diaId; }
    public void setDiaId(Long diaId) { this.diaId = diaId; }
    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }
    public String getValor() { return valor; }
    public void setValor(String valor) { this.valor = valor; }
    public String getCanal() { return canal; }
    public void setCanal(String canal) { this.canal = canal; }
    public String getFormaPagamento() { return formaPagamento; }
    public void setFormaPagamento(String formaPagamento) { this.formaPagamento = formaPagamento; }
    public String getValorRecebido() { return valorRecebido; }
    public void setValorRecebido(String valorRecebido) { this.valorRecebido = valorRecebido; }
    public String getTroco() { return troco; }
    public void setTroco(String troco) { this.troco = troco; }
    public String getCategoria() { return categoria; }
    public void setCategoria(String categoria) { this.categoria = categoria; }
    public String getOrigemRecurso() { return origemRecurso; }
    public void setOrigemRecurso(String origemRecurso) { this.origemRecurso = origemRecurso; }
    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }
    public String getOrigem() { return origem; }
    public void setOrigem(String origem) { this.origem = origem; }
    public String getRegistradoEm() { return registradoEm; }
    public void setRegistradoEm(String registradoEm) { this.registradoEm = registradoEm; }
    public boolean isEstornado() { return estornado; }
    public void setEstornado(boolean estornado) { this.estornado = estornado; }
    public String getEstornadoEm() { return estornadoEm; }
    public void setEstornadoEm(String estornadoEm) { this.estornadoEm = estornadoEm; }
}
