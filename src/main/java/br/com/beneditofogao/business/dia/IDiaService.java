package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.services.IGenericService;

public interface IDiaService extends IGenericService<DiaDTO> {

    DiaDTO buscarAtual();
}
