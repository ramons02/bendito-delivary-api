package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.validations.IGenericValidation;

public interface IDiaValidation extends IGenericValidation<DiaModel> {

    Long interpretarDiaId(String diaId);

    void validarEncerramento(DiaModel dia, DiaModel emAndamento);

    void validarTemMovimentacoes(boolean existe);

    void validarDiaAceitaEscrita(DiaModel dia, DiaModel emAndamento);
}
