package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.core.validations.Validator;
import java.math.BigDecimal;

public interface ILancamentoValidation extends Validator<LancamentoDTO> {

    void validar(LancamentoDTO entrada);

    BigDecimal interpretarValor(String valor);

    CanalVenda interpretarCanal(String canal);

    FormaPagamento interpretarFormaPagamento(String formaPagamento);

    String normalizarDescricao(String descricao);

    BigDecimal interpretarValorRecebido(String valorRecebido);
}
