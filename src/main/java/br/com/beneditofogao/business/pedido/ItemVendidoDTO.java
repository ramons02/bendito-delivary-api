package br.com.beneditofogao.business.pedido;

/** Uma linha da relação de itens vendidos na resposta da rota, com o valor em texto decimal de duas casas. */
public record ItemVendidoDTO(String nome, int quantidade, String valor) {
}
