package br.com.beneditofogao.business.dia;

/**
 * Total vendido em uma forma de pagamento digital, com o código fixo da HU-003 e
 * o valor como texto decimal com duas casas.
 */
public record FormaPagamentoTotalDTO(String formaPagamento, String total) {
}
