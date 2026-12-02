package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.dtos.BaseDTO;

public class DiaDTO extends BaseDTO {

    private String dataInicio;
    private String horaInicio;
    private String estado;
    private String encerradoEm;
    private boolean iniciadoEmDataAnterior;
    private long totalLancamentos;
    private String totalEntradas;
    private String totalDespesas;
    private String totalSangrias;
    private String resultado;

    public String getDataInicio() { return dataInicio; }
    public void setDataInicio(String dataInicio) { this.dataInicio = dataInicio; }
    public String getHoraInicio() { return horaInicio; }
    public void setHoraInicio(String horaInicio) { this.horaInicio = horaInicio; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public String getEncerradoEm() { return encerradoEm; }
    public void setEncerradoEm(String encerradoEm) { this.encerradoEm = encerradoEm; }
    public boolean isIniciadoEmDataAnterior() { return iniciadoEmDataAnterior; }
    public void setIniciadoEmDataAnterior(boolean iniciadoEmDataAnterior) {
        this.iniciadoEmDataAnterior = iniciadoEmDataAnterior;
    }
    public long getTotalLancamentos() { return totalLancamentos; }
    public void setTotalLancamentos(long totalLancamentos) { this.totalLancamentos = totalLancamentos; }
    public String getTotalEntradas() { return totalEntradas; }
    public void setTotalEntradas(String totalEntradas) { this.totalEntradas = totalEntradas; }
    public String getTotalDespesas() { return totalDespesas; }
    public void setTotalDespesas(String totalDespesas) { this.totalDespesas = totalDespesas; }
    public String getTotalSangrias() { return totalSangrias; }
    public void setTotalSangrias(String totalSangrias) { this.totalSangrias = totalSangrias; }
    public String getResultado() { return resultado; }
    public void setResultado(String resultado) { this.resultado = resultado; }
}
