package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.domains.BaseModel;
import jakarta.persistence.Column;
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

    public LocalDate getDataInicio() { return dataInicio; }
    public void setDataInicio(LocalDate dataInicio) { this.dataInicio = dataInicio; }
    public LocalTime getHoraInicio() { return horaInicio; }
    public void setHoraInicio(LocalTime horaInicio) { this.horaInicio = horaInicio; }
    public EstadoDia getEstado() { return estado; }
    public void setEstado(EstadoDia estado) { this.estado = estado; }
    public OffsetDateTime getEncerradoEm() { return encerradoEm; }
    public void setEncerradoEm(OffsetDateTime encerradoEm) { this.encerradoEm = encerradoEm; }
}
