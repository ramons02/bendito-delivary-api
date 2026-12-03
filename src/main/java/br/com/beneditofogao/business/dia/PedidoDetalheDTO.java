package br.com.beneditofogao.business.dia;

/**
 * Um pedido do dia encerrado (HU-015, com a marca de cancelado da HU-017). O
 * {@code registradoEm} é data e hora com fuso, e o {@code total}, texto decimal.
 */
public record PedidoDetalheDTO(
        Long id,
        int numero,
        String registradoEm,
        String cliente,
        int quantidadeItens,
        String formaPagamento,
        String total,
        boolean cancelado) {
}
