package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.services.IGenericService;
import java.util.List;

public interface IDiaService extends IGenericService<DiaDTO> {

    DiaDTO buscarAtual();

    EncerramentoDiaDTO encerrarDia(String diaId);

    List<DiaDTO> listarEncerrados();
}
