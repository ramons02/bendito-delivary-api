package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.repositories.IGenericRepository;
import java.util.List;
import java.util.Optional;

public interface IDiaRepository extends IGenericRepository<DiaModel> {

    Optional<DiaModel> buscarEmAndamento();

    Optional<DiaModel> buscarEmAndamentoParaAtualizacao();

    void encerrar(DiaModel dia);

    DiaModel inserirNovoDia(DiaModel dia);

    List<DiaComResumo> listarEncerradosComResumo();

    boolean existeLancamento(Long diaId);

    DiaResumo resumo(Long diaId);

    record DiaComResumo(DiaModel dia, DiaResumo resumo) {
    }
}
