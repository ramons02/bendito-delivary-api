package br.com.beneditofogao.business.dia;

/**
 * Valores do fechamento registrados pela HU-008 e a situação derivada da
 * diferença. Os cinco campos são nulos quando o dia foi encerrado sem a
 * conferência; senão, nenhum é.
 */
public record FechamentoDetalheDTO(
        String trocoInicial,
        String valorEsperado,
        String valorContado,
        String diferenca,
        String situacao) {
}
