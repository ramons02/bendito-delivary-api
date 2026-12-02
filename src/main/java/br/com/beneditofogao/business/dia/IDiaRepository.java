package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.repositories.IGenericRepository;
import java.util.Optional;

public interface IDiaRepository extends IGenericRepository<DiaModel> {

    Optional<DiaModel> buscarEmAndamento();

    long contarLancamentos(Long diaId);
}
