package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.helpers.IGenericMapper;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

@Component
public class DiaMapper implements IGenericMapper<DiaModel, DiaDTO> {

    private static final DateTimeFormatter HORA_COM_SEGUNDOS = DateTimeFormatter.ofPattern("HH:mm:ss");

    @Override
    public DiaDTO toDto(DiaModel entity) {
        return toDto(entity, 0L, false);
    }

    public DiaDTO toDto(DiaModel entity, long totalLancamentos, boolean iniciadoEmDataAnterior) {
        DiaDTO dto = new DiaDTO();
        dto.setId(entity.getId());
        dto.setAtivo(entity.isAtivo());
        dto.setDataInicio(entity.getDataInicio() == null ? null : entity.getDataInicio().toString());
        dto.setHoraInicio(entity.getHoraInicio() == null ? null : entity.getHoraInicio().format(HORA_COM_SEGUNDOS));
        dto.setEstado(entity.getEstado() == null ? null : entity.getEstado().name());
        dto.setTotalLancamentos(totalLancamentos);
        dto.setIniciadoEmDataAnterior(iniciadoEmDataAnterior);
        return dto;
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
