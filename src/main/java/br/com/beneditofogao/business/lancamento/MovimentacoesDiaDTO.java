package br.com.beneditofogao.business.lancamento;

import java.util.List;

/**
 * Resposta da listagem das movimentações de um dia: o estado do dia e os
 * lançamentos, lidos no mesmo instante.
 */
public class MovimentacoesDiaDTO {

    private Long diaId;
    private String estado;
    private List<LancamentoDTO> itens;

    public MovimentacoesDiaDTO() {
    }

    public MovimentacoesDiaDTO(Long diaId, String estado, List<LancamentoDTO> itens) {
        this.diaId = diaId;
        this.estado = estado;
        this.itens = itens;
    }

    public Long getDiaId() { return diaId; }
    public void setDiaId(Long diaId) { this.diaId = diaId; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public List<LancamentoDTO> getItens() { return itens; }
    public void setItens(List<LancamentoDTO> itens) { this.itens = itens; }
}
