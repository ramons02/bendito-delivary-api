package br.com.beneditofogao.business.dia;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Formato dos identificadores recebidos no caminho das rotas de dia e de
 * lançamento. Só valem dígitos ASCII dentro do alcance de {@code Long}: sinal,
 * espaço, dígitos de outros alfabetos e números grandes demais são tratados como
 * não encontrados, nunca como erro interno. Zeros à esquerda são aceitos.
 */
public final class IdRotaFormato {

    /** Só dígitos ASCII: sem sinal, sem espaço e sem dígitos de outros alfabetos. */
    private static final Pattern SOMENTE_DIGITOS = Pattern.compile("[0-9]+");

    private IdRotaFormato() {
    }

    /** Devolve o identificador interpretado, ou vazio quando o texto não vale. */
    public static Optional<Long> interpretar(String id) {
        if (id == null || !SOMENTE_DIGITOS.matcher(id).matches()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Long.parseLong(id));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
