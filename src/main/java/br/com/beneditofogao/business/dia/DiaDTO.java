package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.dtos.BaseDTO;
import com.fasterxml.jackson.annotation.JsonInclude;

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

    // Valores da conferência (HU-008): só no dia encerrado da resposta do encerramento.
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String trocoInicial;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String valorEsperado;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String valorContado;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String diferenca;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String situacao;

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
    public String getTrocoInicial() { return trocoInicial; }
    public void setTrocoInicial(String trocoInicial) { this.trocoInicial = trocoInicial; }
    public String getValorEsperado() { return valorEsperado; }
    public void setValorEsperado(String valorEsperado) { this.valorEsperado = valorEsperado; }
    public String getValorContado() { return valorContado; }
    public void setValorContado(String valorContado) { this.valorContado = valorContado; }
    public String getDiferenca() { return diferenca; }
    public void setDiferenca(String diferenca) { this.diferenca = diferenca; }
    public String getSituacao() { return situacao; }
    public void setSituacao(String situacao) { this.situacao = situacao; }
}
