package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.business.lancamento.FormaPagamento;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Monta o resumo do dia a partir do dia e dos valores já calculados. Só formata:
 * não soma nem arredonda.
 */
@Component
public class ResumoDiaMapper {

    private static final DateTimeFormatter HORA_COM_SEGUNDOS = DateTimeFormatter.ofPattern("HH:mm:ss");

    /** Valores do resumo já calculados pelo serviço. */
    public record Valores(
            ResumoDiaTotais totais,
            BigDecimal dinheiroEmGaveta,
            BigDecimal recebimentosDigitais,
            BigDecimal resultado) {
    }

    public ResumoDiaDTO toDto(DiaModel dia, Valores valores) {
        ResumoDiaTotais totais = valores.totais();
        List<FormaPagamentoTotalDTO> porForma = ResumoDiaRepositoryImpl.FORMAS_DIGITAIS.stream()
                .map(forma -> new FormaPagamentoTotalDTO(forma.name(), texto(totais.totalDaForma(forma))))
                .toList();
        return new ResumoDiaDTO(
                dia.getId(),
                dia.getEstado() == null ? null : dia.getEstado().name(),
                dia.getDataInicio() == null ? null : dia.getDataInicio().toString(),
                dia.getHoraInicio() == null ? null : dia.getHoraInicio().format(HORA_COM_SEGUNDOS),
                texto(totais.vendasEmDinheiro()),
                texto(totais.saidasDaGaveta()),
                texto(valores.dinheiroEmGaveta()),
                texto(valores.recebimentosDigitais()),
                porForma,
                texto(totais.totalEntradas()),
                texto(totais.despesas()),
                texto(totais.sangrias()),
                texto(valores.resultado()),
                valores.dinheiroEmGaveta().signum() < 0,
                valores.resultado().signum() < 0);
    }

    /** Texto decimal com duas casas, com sinal de menos nos negativos e "0.00" no zero. */
    static String texto(BigDecimal valor) {
        BigDecimal base = valor == null ? BigDecimal.ZERO : valor;
        return base.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
    }

    static List<FormaPagamento> formasDigitais() {
        return ResumoDiaRepositoryImpl.FORMAS_DIGITAIS;
    }
}
