package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.core.services.IGenericService;

public interface ILancamentoService extends IGenericService<LancamentoDTO> {

    /**
     * Ponto de entrada da rota de lançamentos: valida os campos conforme o tipo e
     * despacha para a venda ou para a saída.
     */
    LancamentoDTO registrar(String diaId, LancamentoDTO entrada);

    /** Venda da rota de lançamentos, com origem {@link OrigemLancamento#MANUAL}. */
    LancamentoDTO registrarVenda(String diaId, LancamentoDTO entrada);

    /**
     * Venda com a origem informada: mesma validação, guarda do dia, troco e relógio da
     * venda manual. O pedido chama com {@link OrigemLancamento#PEDIDO}, dentro
     * da transação dele.
     */
    LancamentoDTO registrarVenda(String diaId, LancamentoDTO entrada, OrigemLancamento origem);

    /** Grava uma saída já validada. Só é chamado por {@link #registrar}. */
    LancamentoDTO registrarSaida(String diaId, LancamentoDTO entrada);

    /** Todas as movimentações do dia, inclusive as estornadas, com o estado do dia. */
    MovimentacoesDiaDTO listar(String diaId);

    /**
     * Marca a movimentação como estornada, com o momento do relógio do restaurante.
     * Só no dia em andamento, uma única vez, sem alterar nenhum outro campo.
     */
    LancamentoDTO estornar(String diaId, String lancamentoId);
}
