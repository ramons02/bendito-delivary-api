package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Datas do filtro do histórico. Aceita só {@code AAAA-MM-DD} em dígitos ASCII, sem
 * aparar espaços, e uma data que exista no calendário, por análise estrita. As
 * datas chegam como texto para que um valor inválido seja recusado com a mensagem
 * fixa, e não vire erro de conversão.
 */
@Component
public class HistoricoValidation implements IHistoricoValidation {

    static final String CAMPO_DATA_INICIAL = "dataInicial";
    static final String CAMPO_DATA_FINAL = "dataFinal";
    static final String DATA_INICIAL_INVALIDA = "Informe a data inicial no formato AAAA-MM-DD.";
    static final String DATA_FINAL_INVALIDA = "Informe a data final no formato AAAA-MM-DD.";

    private static final Pattern FORMATO = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");
    private static final DateTimeFormatter ESTRITO =
            DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

    @Override
    public PeriodoFiltro interpretar(String dataInicial, String dataFinal) {
        LocalDate inicial = data(dataInicial, CAMPO_DATA_INICIAL, DATA_INICIAL_INVALIDA);
        LocalDate fim = data(dataFinal, CAMPO_DATA_FINAL, DATA_FINAL_INVALIDA);
        return new PeriodoFiltro(inicial, fim);
    }

    private static LocalDate data(String texto, String campo, String mensagem) {
        if (texto == null || texto.isEmpty()) {
            return null;
        }
        if (!FORMATO.matcher(texto).matches()) {
            throw new FieldValidationException(campo, mensagem);
        }
        try {
            return LocalDate.parse(texto, ESTRITO);
        } catch (DateTimeParseException e) {
            throw new FieldValidationException(campo, mensagem);
        }
    }
}
