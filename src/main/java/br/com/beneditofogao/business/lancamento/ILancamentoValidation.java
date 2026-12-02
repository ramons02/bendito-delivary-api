package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.core.validations.Validator;
import java.math.BigDecimal;

public interface ILancamentoValidation extends Validator<LancamentoDTO> {

    /**
     * Confere o lançamento conforme o tipo, na ordem do contrato: tipo, valor, canal,
     * forma de pagamento, valor recebido, categoria, origem do recurso e descrição.
     */
    void validar(LancamentoDTO entrada);

    /** Confere uma venda, com as regras e a ordem da venda. */
    void validarVenda(LancamentoDTO entrada);

    BigDecimal interpretarValor(String valor);

    CanalVenda interpretarCanal(String canal);

    FormaPagamento interpretarFormaPagamento(String formaPagamento);

    String normalizarDescricao(String descricao);

    BigDecimal interpretarValorRecebido(String valorRecebido);

    CategoriaSaida interpretarCategoria(String categoria);

    /** Origem do recurso da saída. Na sangria sem origem, vale a gaveta. */
    OrigemRecurso interpretarOrigemRecurso(String origemRecurso, CategoriaSaida categoria);
}
