package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.core.repositories.IGenericRepository;

public interface ILancamentoRepository extends IGenericRepository<LancamentoModel> {

    LancamentoModel inserir(LancamentoModel lancamento);
}
