package br.com.beneditofogao.business.pedido;

/** Total da relação de itens vendidos: {@code 0} e {@code "0.00"} quando ela é vazia. */
public record TotalItensVendidosDTO(int quantidade, String valor) {
}
