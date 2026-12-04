package br.com.beneditofogao.business.cardapio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ItemCardapioMapperTest {

    private final ItemCardapioMapper mapper = new ItemCardapioMapper();

    @Test
    void toDtoFormataOPrecoComDuasCasas() {
        assertEquals("28.00", mapper.toDto(item(7L, "Marmita grande", "28", true)).getPreco());
        assertEquals("8.50", mapper.toDto(item(8L, "Suco", "8.5", true)).getPreco());
        assertEquals("99999.99", mapper.toDto(item(9L, "Caro", "99999.99", true)).getPreco());
    }

    @Test
    void toDtoMapeiaIdNomeESituacao() {
        ItemCardapioDTO ativo = mapper.toDto(item(7L, "Marmita grande", "28.00", true));
        assertEquals(7L, ativo.getId());
        assertEquals("Marmita grande", ativo.getNome());
        assertTrue(ativo.isAtivo());
        assertFalse(mapper.toDto(item(8L, "Suco", "8.00", false)).isAtivo());
    }

    @Test
    void toDtoSemPrecoDevolvePrecoNulo() {
        assertNull(mapper.toDto(item(1L, "Sem preço", null, true)).getPreco());
    }

    @Test
    void paraModelConverteOPrecoEmEscalaDois() {
        ItemCardapioModel model = mapper.paraModel(new ItemCardapioEntrada("Suco natural", "9.5"));
        assertEquals("Suco natural", model.getNome());
        assertEquals(new BigDecimal("9.50"), model.getPreco());
        assertEquals(2, model.getPreco().scale());
        assertEquals(new BigDecimal("8.00"), mapper.paraModel(new ItemCardapioEntrada("X", "8")).getPreco());
    }

    @Test
    void toEntityDevolveOModeloDoDto() {
        ItemCardapioDTO dto = new ItemCardapioDTO();
        dto.setId(3L);
        dto.setNome("Bolo");
        dto.setPreco("6.00");
        dto.setAtivo(true);
        ItemCardapioModel model = mapper.toEntity(dto);
        assertEquals(3L, model.getId());
        assertEquals("Bolo", model.getNome());
        assertEquals(new BigDecimal("6.00"), model.getPreco());
        assertTrue(model.isAtivo());
        dto.setPreco(null);
        assertNull(mapper.toEntity(dto).getPreco());
    }

    private static ItemCardapioModel item(Long id, String nome, String preco, boolean ativo) {
        ItemCardapioModel m = new ItemCardapioModel();
        m.setId(id);
        m.setNome(nome);
        m.setPreco(preco == null ? null : new BigDecimal(preco));
        m.setAtivo(ativo);
        return m;
    }
}
