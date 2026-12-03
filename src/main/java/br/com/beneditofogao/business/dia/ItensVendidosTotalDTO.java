package br.com.beneditofogao.business.dia;

/** Soma da relação de itens vendidos: {@code 0} e {@code "0.00"} quando ela é vazia. */
public record ItensVendidosTotalDTO(int quantidade, String valor) {
}
