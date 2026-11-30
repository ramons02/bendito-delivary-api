package br.com.beneditofogao.business.cardapio;

import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;
import br.com.beneditofogao.core.services.GenericService;
import org.springframework.stereotype.Service;

@Service("businessItemCardapioService")
public class ItemCardapioService extends GenericService<ItemCardapioModel, ItemCardapioDTO, IItemCardapioRepository>
        implements IItemCardapioService {

    private final ItemCardapioMapper mapper;
    private final IItemCardapioValidation validation;

    public ItemCardapioService(IItemCardapioRepository repository, ItemCardapioMapper mapper,
                               IItemCardapioValidation validation) {
        super(repository, "Item do cardápio");
        this.mapper = mapper;
        this.validation = validation;
    }

    @Override
    public ItemCardapioDTO salvar(ItemCardapioModel item) {
        item.setNome(item.getNome() == null ? null : item.getNome().trim());
        validation.validar(item);
        return executarComTratamentoDuplicidade(() -> mapper.toDto(repository.salvar(item)));
    }

    @Override
    public ItemCardapioDTO atualizar(Long id, ItemCardapioModel item) {
        if (repository.buscarPorId(id).isEmpty()) {
            throw new EntidadeNaoEncontradaException("Item do cardápio", id);
        }
        item.setId(id);
        item.setNome(item.getNome() == null ? null : item.getNome().trim());
        validation.validar(item);
        executarComTratamentoDuplicidade(() -> repository.atualizar(item));
        return buscarPorId(id);
    }

    @Override
    protected ItemCardapioDTO toDTO(ItemCardapioModel entity) {
        return mapper.toDto(entity);
    }
}
