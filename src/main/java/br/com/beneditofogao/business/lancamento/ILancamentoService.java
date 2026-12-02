package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.core.services.IGenericService;

public interface ILancamentoService extends IGenericService<LancamentoDTO> {

    LancamentoDTO registrarVenda(String diaId, LancamentoDTO entrada);
}
