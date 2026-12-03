package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.domains.BaseModel;
import jakarta.persistence.Column;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;

public class DiaModel extends BaseModel {

    @Column(name = "data_inicio")
    private LocalDate dataInicio;

    @Column(name = "hora_inicio")
    private LocalTime horaInicio;

    @Column(name = "estado")
    private EstadoDia estado;

    @Column(name = "encerrado_em")
    private OffsetDateTime encerradoEm;

    // Valores da conferência, gravados no encerramento (HU-008). Nulos no dia em andamento.
    @Column(name = "troco_inicial")
    private BigDecimal trocoInicial;

    @Column(name = "valor_esperado")
    private BigDecimal valorEsperado;

    @Column(name = "valor_contado")
    private BigDecimal valorContado;

    @Column(name = "diferenca")
    private BigDecimal diferenca;

    public LocalDate getDataInicio() { return dataInicio; }
    public void setDataInicio(LocalDate dataInicio) { this.dataInicio = dataInicio; }
    public LocalTime getHoraInicio() { return horaInicio; }
    public void setHoraInicio(LocalTime horaInicio) { this.horaInicio = horaInicio; }
    public EstadoDia getEstado() { return estado; }
    public void setEstado(EstadoDia estado) { this.estado = estado; }
    public OffsetDateTime getEncerradoEm() { return encerradoEm; }
    public void setEncerradoEm(OffsetDateTime encerradoEm) { this.encerradoEm = encerradoEm; }
    public BigDecimal getTrocoInicial() { return trocoInicial; }
    public void setTrocoInicial(BigDecimal trocoInicial) { this.trocoInicial = trocoInicial; }
    public BigDecimal getValorEsperado() { return valorEsperado; }
    public void setValorEsperado(BigDecimal valorEsperado) { this.valorEsperado = valorEsperado; }
    public BigDecimal getValorContado() { return valorContado; }
    public void setValorContado(BigDecimal valorContado) { this.valorContado = valorContado; }
    public BigDecimal getDiferenca() { return diferenca; }
    public void setDiferenca(BigDecimal diferenca) { this.diferenca = diferenca; }
}
