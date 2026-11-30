package br.com.beneditofogao.business.cardapio;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.core.exceptions.NegocioException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ItemCardapioValidationTest {

    private final ItemCardapioValidation validation = new ItemCardapioValidation();

    @Test
    void naoLancaExcecaoQuandoItemValido() {
        assertDoesNotThrow(() -> validation.validar(itemValido()));
    }

    @Test
    void lancaExcecaoQuandoNomeEstaVazio() {
        ItemCardapioModel item = itemValido();
        item.setNome("  ");
        var ex = assertThrows(NegocioException.class, () -> validation.validar(item));
        assertTrue(ex.getMessage().contains("Nome do item"));
    }

    @Test
    void lancaExcecaoQuandoNomeExcedeOLimite() {
        ItemCardapioModel item = itemValido();
        item.setNome("a".repeat(ItemCardapioValidation.TAMANHO_MAXIMO_NOME + 1));
        var ex = assertThrows(NegocioException.class, () -> validation.validar(item));
        assertTrue(ex.getMessage().contains("no máximo"));
    }

    @Test
    void lancaExcecaoQuandoPrecoEstaAusente() {
        ItemCardapioModel item = itemValido();
        item.setPreco(null);
        var ex = assertThrows(NegocioException.class, () -> validation.validar(item));
        assertTrue(ex.getMessage().contains("Preço"));
    }

    @Test
    void lancaExcecaoQuandoPrecoNaoEMaiorQueZero() {
        for (String valor : new String[] {"0", "-1.50"}) {
            ItemCardapioModel item = itemValido();
            item.setPreco(new BigDecimal(valor));
            var ex = assertThrows(NegocioException.class, () -> validation.validar(item));
            assertTrue(ex.getMessage().contains("maior que zero"));
        }
    }

    private ItemCardapioModel itemValido() {
        ItemCardapioModel item = new ItemCardapioModel();
        item.setNome("Marmita grande");
        item.setPreco(new BigDecimal("28.00"));
        return item;
    }
}
