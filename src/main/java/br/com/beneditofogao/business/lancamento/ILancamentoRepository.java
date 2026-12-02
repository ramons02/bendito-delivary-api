package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.core.repositories.IGenericRepository;
import java.util.List;

public interface ILancamentoRepository extends IGenericRepository<LancamentoModel> {

    LancamentoModel inserir(LancamentoModel lancamento);

    List<LancamentoModel> listarPorDia(Long diaId);
}
