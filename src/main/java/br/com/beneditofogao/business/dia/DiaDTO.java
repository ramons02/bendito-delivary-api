package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.dtos.BaseDTO;

public class DiaDTO extends BaseDTO {

    private String dataInicio;
    private String horaInicio;
    private String estado;
    private boolean iniciadoEmDataAnterior;
    private long totalLancamentos;

    public String getDataInicio() { return dataInicio; }
    public void setDataInicio(String dataInicio) { this.dataInicio = dataInicio; }
    public String getHoraInicio() { return horaInicio; }
    public void setHoraInicio(String horaInicio) { this.horaInicio = horaInicio; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public boolean isIniciadoEmDataAnterior() { return iniciadoEmDataAnterior; }
    public void setIniciadoEmDataAnterior(boolean iniciadoEmDataAnterior) {
        this.iniciadoEmDataAnterior = iniciadoEmDataAnterior;
    }
    public long getTotalLancamentos() { return totalLancamentos; }
    public void setTotalLancamentos(long totalLancamentos) { this.totalLancamentos = totalLancamentos; }
}
