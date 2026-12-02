package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.core.repositories.IGenericRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

public interface ILancamentoRepository extends IGenericRepository<LancamentoModel> {

    LancamentoModel inserir(LancamentoModel lancamento);

    List<LancamentoModel> listarPorDia(Long diaId);

    Optional<LancamentoModel> buscarPorIdNoDia(Long id, Long diaId);

    /**
     * Grava o momento do estorno só se o lançamento ainda não foi estornado e
     * devolve a quantidade de linhas alteradas.
     */
    int marcarEstornado(Long id, Long diaId, OffsetDateTime instante);
}
