package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.core.helpers.IGenericMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

@Component
public class LancamentoMapper implements IGenericMapper<LancamentoModel, LancamentoDTO> {

    @Override
    public LancamentoDTO toDto(LancamentoModel entity) {
        LancamentoDTO dto = new LancamentoDTO();
        dto.setId(entity.getId());
        dto.setAtivo(entity.isAtivo());
        dto.setDiaId(entity.getDiaId());
        dto.setTipo(entity.getTipo() == null ? null : entity.getTipo().name());
        dto.setValor(valor(entity.getValor()));
        dto.setCanal(entity.getCanal() == null ? null : entity.getCanal().name());
        dto.setFormaPagamento(entity.getFormaPagamento() == null ? null : entity.getFormaPagamento().name());
        dto.setValorRecebido(valor(entity.getValorRecebido()));
        dto.setTroco(valor(entity.getTroco()));
        dto.setCategoria(entity.getCategoria() == null ? null : entity.getCategoria().name());
        dto.setOrigemRecurso(entity.getOrigemRecurso() == null ? null : entity.getOrigemRecurso().name());
        dto.setDescricao(entity.getDescricao());
        dto.setOrigem(entity.getOrigem() == null ? null : entity.getOrigem().name());
        dto.setRegistradoEm(dataHora(entity.getRegistradoEm()));
        dto.setEstornado(entity.getEstornadoEm() != null);
        dto.setEstornadoEm(dataHora(entity.getEstornadoEm()));
        return dto;
    }

    private String dataHora(OffsetDateTime momento) {
        return momento == null
                ? null
                : momento.withNano(0).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    private String valor(BigDecimal valor) {
        return valor == null ? null : valor.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    @Override
    public LancamentoModel toEntity(LancamentoDTO dto) {
        LancamentoModel model = new LancamentoModel();
        model.setId(dto.getId());
        model.setAtivo(dto.isAtivo());
        model.setDiaId(dto.getDiaId());
        model.setTipo(dto.getTipo() == null ? null : LancamentoTipo.valueOf(dto.getTipo()));
        model.setCanal(dto.getCanal() == null ? null : CanalVenda.valueOf(dto.getCanal()));
        model.setFormaPagamento(dto.getFormaPagamento() == null
                ? null
                : FormaPagamento.valueOf(dto.getFormaPagamento()));
        model.setCategoria(dto.getCategoria() == null ? null : CategoriaSaida.valueOf(dto.getCategoria()));
        model.setOrigemRecurso(dto.getOrigemRecurso() == null
                ? null
                : OrigemRecurso.valueOf(dto.getOrigemRecurso()));
        model.setDescricao(dto.getDescricao());
        model.setOrigem(dto.getOrigem() == null ? null : OrigemLancamento.valueOf(dto.getOrigem()));
        return model;
    }
}
