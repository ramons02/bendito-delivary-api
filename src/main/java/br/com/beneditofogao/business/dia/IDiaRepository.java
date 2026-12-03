package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.repositories.IGenericRepository;
import java.util.List;
import java.util.Optional;

public interface IDiaRepository extends IGenericRepository<DiaModel> {

    Optional<DiaModel> buscarEmAndamento();

    Optional<DiaModel> buscarEmAndamentoParaAtualizacao();

    /**
     * Encerra o dia em andamento e grava, no mesmo UPDATE, o momento do encerramento
     * e os quatro valores da conferência (HU-008).
     */
    void encerrar(DiaModel dia);

    DiaModel inserirNovoDia(DiaModel dia);

    /**
     * Dias encerrados com as somas de cada dia, do encerramento mais recente para o
     * mais antigo. Filtra pela data de início, cada ponta só quando informada; sem
     * datas, devolve todos, como na HU-002.
     */
    List<DiaComResumo> listarEncerradosComResumo(PeriodoFiltro filtro);

    /** Se existe algum dia encerrado, com qualquer data. */
    boolean existeDiaEncerrado();

    boolean existeLancamento(Long diaId);

    DiaResumo resumo(Long diaId);

    record DiaComResumo(DiaModel dia, DiaResumo resumo) {
    }
}
