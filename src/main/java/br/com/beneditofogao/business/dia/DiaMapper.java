package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.helpers.IGenericMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

@Component
public class DiaMapper implements IGenericMapper<DiaModel, DiaDTO> {

    private static final DateTimeFormatter HORA_COM_SEGUNDOS = DateTimeFormatter.ofPattern("HH:mm:ss");

    @Override
    public DiaDTO toDto(DiaModel entity) {
        return toDto(entity, DiaResumo.vazio(), false);
    }

    public DiaDTO toDto(DiaModel entity, DiaResumo resumo, boolean iniciadoEmDataAnterior) {
        DiaDTO dto = new DiaDTO();
        dto.setId(entity.getId());
        dto.setAtivo(entity.isAtivo());
        dto.setDataInicio(entity.getDataInicio() == null ? null : entity.getDataInicio().toString());
        dto.setHoraInicio(entity.getHoraInicio() == null ? null : entity.getHoraInicio().format(HORA_COM_SEGUNDOS));
        dto.setEstado(entity.getEstado() == null ? null : entity.getEstado().name());
        dto.setEncerradoEm(entity.getEncerradoEm() == null
                ? null
                : entity.getEncerradoEm().withNano(0).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        dto.setTotalLancamentos(resumo.totalLancamentos());
        dto.setTotalEntradas(valor(resumo.totalEntradas()));
        dto.setTotalDespesas(valor(resumo.totalDespesas()));
        dto.setTotalSangrias(valor(resumo.totalSangrias()));
        dto.setResultado(valor(resumo.resultado()));
        dto.setIniciadoEmDataAnterior(iniciadoEmDataAnterior);
        return dto;
    }

    /**
     * Acrescenta ao DTO os valores da conferência gravados no dia, com a situação
     * derivada da diferença. Usado só no dia encerrado da resposta do encerramento;
     * campos nulos ficam fora da resposta.
     */
    public DiaDTO comConferencia(DiaDTO dto, DiaModel entity) {
        dto.setTrocoInicial(valorOuNulo(entity.getTrocoInicial()));
        dto.setValorEsperado(valorOuNulo(entity.getValorEsperado()));
        dto.setValorContado(valorOuNulo(entity.getValorContado()));
        dto.setDiferenca(valorOuNulo(entity.getDiferenca()));
        dto.setSituacao(entity.getDiferenca() == null
                ? null
                : FechamentoCalculo.situacao(entity.getDiferenca()).name());
        return dto;
    }

    private String valorOuNulo(BigDecimal valor) {
        return valor == null ? null : valor(valor);
    }

    private String valor(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    @Override
    public DiaModel toEntity(DiaDTO dto) {
        DiaModel model = new DiaModel();
        model.setId(dto.getId());
        model.setAtivo(dto.isAtivo());
        model.setDataInicio(dto.getDataInicio() == null ? null : LocalDate.parse(dto.getDataInicio()));
        model.setHoraInicio(dto.getHoraInicio() == null ? null : LocalTime.parse(dto.getHoraInicio()));
        model.setEstado(dto.getEstado() == null ? null : EstadoDia.valueOf(dto.getEstado()));
        return model;
    }
}
