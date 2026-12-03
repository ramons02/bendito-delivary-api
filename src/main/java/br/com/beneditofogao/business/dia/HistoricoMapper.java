package br.com.beneditofogao.business.dia;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Monta a resposta do histórico. Os decimais saem com duas casas e
 * {@code toPlainString}, sem arredondar: zero sai {@code "0.00"} e o negativo leva
 * o sinal de menos. Datas e horas saem nos mesmos formatos da HU-002.
 */
@Component
public class HistoricoMapper {

    private static final DateTimeFormatter HORA_COM_SEGUNDOS = DateTimeFormatter.ofPattern("HH:mm:ss");

    /** Dia encerrado com as somas e a situação já derivada pelo serviço (nula sem diferença). */
    public record Item(DiaModel dia, DiaResumo resumo, FechamentoCalculo.Situacao situacao) {
    }

    /** Totais do período, somados pelo serviço a partir dos itens. */
    public record Totais(long quantidadeDias, BigDecimal totalEntradas, BigDecimal totalDespesas,
                         BigDecimal totalSangrias, BigDecimal resultado) {
    }

    public HistoricoDTO toDto(LocalDate hoje, boolean historicoVazio, Totais totais, List<Item> itens) {
        return new HistoricoDTO(
                hoje.toString(),
                historicoVazio,
                new TotaisPeriodoDTO(totais.quantidadeDias(), valor(totais.totalEntradas()),
                        valor(totais.totalDespesas()), valor(totais.totalSangrias()),
                        valor(totais.resultado())),
                itens.stream().map(this::item).toList());
    }

    private HistoricoItemDTO item(Item item) {
        DiaModel dia = item.dia();
        DiaResumo resumo = item.resumo();
        return new HistoricoItemDTO(
                dia.getId(),
                dia.isAtivo(),
                dia.getDataInicio() == null ? null : dia.getDataInicio().toString(),
                dia.getHoraInicio() == null ? null : dia.getHoraInicio().format(HORA_COM_SEGUNDOS),
                dia.getEstado() == null ? null : dia.getEstado().name(),
                dia.getEncerradoEm() == null
                        ? null
                        : dia.getEncerradoEm().withNano(0).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                false,
                resumo.totalLancamentos(),
                valor(resumo.totalEntradas()),
                valor(resumo.totalDespesas()),
                valor(resumo.totalSangrias()),
                valor(resumo.resultado()),
                dia.getDiferenca() == null ? null : valor(dia.getDiferenca()),
                item.situacao() == null ? null : item.situacao().name());
    }

    static String valor(BigDecimal valor) {
        return valor.setScale(2).toPlainString();
    }
}
