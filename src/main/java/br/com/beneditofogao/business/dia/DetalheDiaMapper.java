package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.business.lancamento.LancamentoDTO;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Monta o detalhe do dia encerrado. Os decimais saem com duas casas e
 * {@code toPlainString}, sem arredondar: zero sai {@code "0.00"} e o negativo leva
 * o sinal de menos. Datas e horas saem nos mesmos formatos do histórico.
 */
@Component
public class DetalheDiaMapper {

    private static final DateTimeFormatter HORA_COM_SEGUNDOS = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final ItensVendidosTotalDTO TOTAL_VAZIO = new ItensVendidosTotalDTO(0, valor(BigDecimal.ZERO));

    /** Partes já lidas e calculadas pelo serviço, todas da mesma transação. */
    public record Partes(DiaModel dia, ResumoDiaDTO resumo, FechamentoValores fechamento,
                         FechamentoCalculo.Situacao situacao, List<LancamentoDTO> movimentacoes,
                         List<PedidoDetalheDTO> pedidos) {
    }

    /**
     * Sem pedidos, a relação de itens vendidos é vazia e o total, zerado. A relação
     * preenchida chega com a HU-018.
     */
    public DetalheDiaDTO toDto(Partes partes) {
        DiaModel dia = partes.dia();
        return new DetalheDiaDTO(
                dia.getId(),
                dia.getEstado() == null ? null : dia.getEstado().name(),
                dia.getDataInicio() == null ? null : dia.getDataInicio().toString(),
                dia.getHoraInicio() == null ? null : dia.getHoraInicio().format(HORA_COM_SEGUNDOS),
                dia.getEncerradoEm() == null
                        ? null
                        : dia.getEncerradoEm().withNano(0).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                partes.resumo(),
                fechamento(partes.fechamento(), partes.situacao()),
                List.copyOf(partes.movimentacoes()),
                List.of(),
                TOTAL_VAZIO,
                List.copyOf(partes.pedidos()));
    }

    /** Os cinco campos nulos sem conferência; senão, os quatro valores e a situação. */
    private static FechamentoDetalheDTO fechamento(FechamentoValores valores,
                                                   FechamentoCalculo.Situacao situacao) {
        if (valores == null || !valores.conferido()) {
            return new FechamentoDetalheDTO(null, null, null, null, null);
        }
        return new FechamentoDetalheDTO(
                valorOuNulo(valores.trocoInicial()),
                valorOuNulo(valores.valorEsperado()),
                valorOuNulo(valores.valorContado()),
                valor(valores.diferenca()),
                situacao == null ? null : situacao.name());
    }

    private static String valorOuNulo(BigDecimal valor) {
        return valor == null ? null : valor(valor);
    }

    static String valor(BigDecimal valor) {
        return valor.setScale(2).toPlainString();
    }
}
