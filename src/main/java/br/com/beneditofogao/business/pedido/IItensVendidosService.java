package br.com.beneditofogao.business.pedido;

/**
 * Relação de itens vendidos de um dia. A mesma leitura serve a rota da aba de pedidos,
 * o detalhe do dia encerrado e o CSV do detalhe.
 */
public interface IItensVendidosService {

    /**
     * A relação do dia, ordenada e com o total. Não confere o dia: quem chama já
     * conferiu. Participa da transação de quem chama.
     */
    RelacaoItensVendidos listarPorDia(Long diaId);

    /**
     * Confere o identificador do caminho e a existência do dia e devolve a resposta da
     * rota. Recusa com {@code Dia não encontrado.} o formato inválido e o dia inexistente.
     */
    ItensVendidosDTO obterDoDia(String diaId);
}
