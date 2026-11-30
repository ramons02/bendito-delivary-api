package br.com.beneditofogao.business.cardapio;

import br.com.beneditofogao.core.exceptions.NegocioException;
import br.com.beneditofogao.core.validations.GenericValidation;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

@Component
public class ItemCardapioValidation extends GenericValidation<ItemCardapioModel>
        implements IItemCardapioValidation {

    static final int TAMANHO_MAXIMO_NOME = 60;

    @Override
    public void validar(ItemCardapioModel item) throws NegocioException {
        naoVazio(item.getNome(), "Nome do item");
        if (item.getNome().trim().length() > TAMANHO_MAXIMO_NOME) {
            throw new NegocioException("Nome do item deve ter no máximo " + TAMANHO_MAXIMO_NOME + " caracteres");
        }
        naoNulo(item.getPreco(), "Preço");
        if (item.getPreco().compareTo(BigDecimal.ZERO) <= 0) {
            throw new NegocioException("Preço deve ser maior que zero");
        }
    }
}
