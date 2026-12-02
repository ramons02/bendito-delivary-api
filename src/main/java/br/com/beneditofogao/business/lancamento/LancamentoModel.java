package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.core.domains.BaseModel;
import jakarta.persistence.Column;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class LancamentoModel extends BaseModel {

    @Column(name = "dia_id")
    private Long diaId;

    @Column(name = "tipo")
    private LancamentoTipo tipo;

    @Column(name = "valor")
    private BigDecimal valor;

    @Column(name = "registrado_em")
    private LocalDateTime registradoEm;

    public Long getDiaId() { return diaId; }
    public void setDiaId(Long diaId) { this.diaId = diaId; }
    public LancamentoTipo getTipo() { return tipo; }
    public void setTipo(LancamentoTipo tipo) { this.tipo = tipo; }
    public BigDecimal getValor() { return valor; }
    public void setValor(BigDecimal valor) { this.valor = valor; }
    public LocalDateTime getRegistradoEm() { return registradoEm; }
    public void setRegistradoEm(LocalDateTime registradoEm) { this.registradoEm = registradoEm; }
}
