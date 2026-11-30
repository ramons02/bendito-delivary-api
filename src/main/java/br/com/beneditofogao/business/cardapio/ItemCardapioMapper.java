package br.com.beneditofogao.business.cardapio;

import br.com.beneditofogao.core.helpers.IGenericMapper;
import org.springframework.stereotype.Component;

@Component
public class ItemCardapioMapper implements IGenericMapper<ItemCardapioModel, ItemCardapioDTO> {

    @Override
    public ItemCardapioDTO toDto(ItemCardapioModel entity) {
        ItemCardapioDTO dto = new ItemCardapioDTO();
        dto.setId(entity.getId());
        dto.setAtivo(entity.isAtivo());
        dto.setNome(entity.getNome());
        dto.setPreco(entity.getPreco());
        return dto;
    }

    @Override
    public ItemCardapioModel toEntity(ItemCardapioDTO dto) {
        ItemCardapioModel model = new ItemCardapioModel();
        model.setId(dto.getId());
        model.setAtivo(dto.isAtivo());
        model.setNome(dto.getNome());
        model.setPreco(dto.getPreco());
        return model;
    }
}
