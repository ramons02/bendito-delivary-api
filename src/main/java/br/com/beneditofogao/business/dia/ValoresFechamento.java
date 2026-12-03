package br.com.beneditofogao.business.dia;

import java.math.BigDecimal;

/**
 * Valores da conferência já interpretados. O {@code valorEsperado} é nulo na
 * conferência, que não o recebe.
 */
public record ValoresFechamento(BigDecimal valorContado, BigDecimal trocoInicial,
                                BigDecimal valorEsperado) {
}
