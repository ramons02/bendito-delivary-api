package br.com.beneditofogao.business.cardapio;

import br.com.beneditofogao.core.services.IGenericService;

public interface IItemCardapioService extends IGenericService<ItemCardapioDTO> {

    ItemCardapioDTO salvar(ItemCardapioModel item);

    ItemCardapioDTO atualizar(Long id, ItemCardapioModel item);
}
