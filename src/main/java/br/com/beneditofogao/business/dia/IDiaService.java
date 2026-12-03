package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.services.IGenericService;
import java.util.List;

public interface IDiaService extends IGenericService<DiaDTO> {

    DiaDTO buscarAtual();

    /** Confere o caixa às cegas: calcula o esperado e a diferença sem gravar nada. */
    ConferenciaDTO conferirCaixa(FechamentoEntradaDTO entrada);

    /** Encerra o dia com os valores da conferência, recalculando o esperado sob a trava. */
    EncerramentoDiaDTO encerrarDia(FechamentoEntradaDTO entrada);

    List<DiaDTO> listarEncerrados();
}
