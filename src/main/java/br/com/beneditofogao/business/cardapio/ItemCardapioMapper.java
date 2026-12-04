package br.com.beneditofogao.business.cardapio;

import br.com.beneditofogao.core.helpers.IGenericMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Component;

@Component
public class ItemCardapioMapper implements IGenericMapper<ItemCardapioModel, ItemCardapioDTO> {

    static final int CASAS_DECIMAIS = 2;

    @Override
    public ItemCardapioDTO toDto(ItemCardapioModel entity) {
        ItemCardapioDTO dto = new ItemCardapioDTO();
        dto.setId(entity.getId());
        dto.setAtivo(entity.isAtivo());
        dto.setNome(entity.getNome());
        dto.setPreco(entity.getPreco() == null ? null
                : entity.getPreco().setScale(CASAS_DECIMAIS, RoundingMode.UNNECESSARY).toPlainString());
        return dto;
    }

    @Override
    public ItemCardapioModel toEntity(ItemCardapioDTO dto) {
        ItemCardapioModel model = new ItemCardapioModel();
        model.setId(dto.getId());
        model.setAtivo(dto.isAtivo());
        model.setNome(dto.getNome());
        model.setPreco(dto.getPreco() == null ? null : new BigDecimal(dto.getPreco()));
        return model;
    }

    /** Converte a entrada já normalizada e validada, com o preço em escala 2. */
    public ItemCardapioModel paraModel(ItemCardapioEntrada entrada) {
        ItemCardapioModel model = new ItemCardapioModel();
        model.setNome(entrada.nome());
        model.setPreco(new BigDecimal(entrada.preco()).setScale(CASAS_DECIMAIS, RoundingMode.UNNECESSARY));
        return model;
    }
}
