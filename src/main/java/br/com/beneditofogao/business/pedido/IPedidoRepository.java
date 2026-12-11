package br.com.beneditofogao.business.pedido;

import br.com.beneditofogao.business.lancamento.LancamentoModel;
import java.util.List;
import java.util.Optional;

/**
 * Gravação e leitura dos pedidos com SQL explícito. Não há alteração nem exclusão de
 * pedido: o cancelamento é o estorno da venda ligada.
 */
public interface IPedidoRepository {

    /**
     * Maior número do dia mais 1. Só é seguro depois que a guarda travou a linha do dia,
     * na mesma transação; a restrição única do número no dia é a rede de proteção.
     */
    int proximoNumero(Long diaId);

    /** Grava o pedido, sem os itens, e devolve-o com o identificador gerado. */
    PedidoModel inserir(PedidoModel pedido);

    /** Grava os itens do pedido na ordem da lista, com a posição de 1 em diante. */
    void inserirItens(Long pedidoId, List<ItemPedidoModel> itens);

    /** O pedido com os itens na ordem da posição. */
    Optional<PedidoModel> buscarPorId(Long id);

    /**
     * O pedido só se ele pertence ao dia, com os itens na ordem da posição, sem trava.
     * Pedido de outro dia volta vazio, como o inexistente.
     */
    Optional<PedidoModel> buscarPorIdNoDia(Long pedidoId, Long diaId);

    /**
     * Pedidos do dia com os dados da venda ligada (valor, canal, forma de pagamento, valor
     * recebido, troco e estorno), do mais recente para o mais antigo e, no mesmo instante,
     * pelo número maior. Os itens não vêm: são lidos por {@link #listarItensPorPedidos}.
     */
    List<PedidoComVenda> listarPorDia(Long diaId);

    /**
     * Itens de todos os pedidos informados numa única consulta, por pedido e posição.
     * Lista vazia, sem consulta, quando não há pedidos.
     */
    List<ItemPedidoModel> listarItensPorPedidos(List<Long> pedidoIds);

    /** Pedido da lista do dia com a venda ligada lida pela junção. */
    record PedidoComVenda(PedidoModel pedido, LancamentoModel venda) {
    }
}
