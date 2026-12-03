package br.com.beneditofogao.business.dia;

/** Uma linha da relação de itens vendidos do dia (HU-018), somada dos pedidos não cancelados. */
public record ItemVendidoDetalheDTO(String nome, int quantidade, String valor) {
}
