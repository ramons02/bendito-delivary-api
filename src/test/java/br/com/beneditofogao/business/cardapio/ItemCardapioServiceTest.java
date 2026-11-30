package br.com.beneditofogao.business.cardapio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.core.exceptions.BusinessException;
import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;
import br.com.beneditofogao.core.exceptions.NegocioException;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class ItemCardapioServiceTest {

    @Mock IItemCardapioRepository repository;
    @Mock IItemCardapioValidation validation;

    ItemCardapioService service;

    @BeforeEach
    void preparar() {
        service = new ItemCardapioService(repository, new ItemCardapioMapper(), validation);
    }

    @Test
    void buscarPorIdLancaExcecaoQuandoNaoEncontrado() {
        when(repository.buscarPorId(1L)).thenReturn(Optional.empty());
        assertThrows(EntidadeNaoEncontradaException.class, () -> service.buscarPorId(1L));
    }

    @Test
    void salvarValidaAntesDeGravarEDevolveODto() {
        ItemCardapioModel item = item("  Suco natural  ", "8.00");
        when(repository.salvar(item)).thenAnswer(inv -> {
            item.setId(7L);
            return item;
        });

        ItemCardapioDTO dto = service.salvar(item);

        InOrder ordem = inOrder(validation, repository);
        ordem.verify(validation).validar(item);
        ordem.verify(repository).salvar(item);
        assertEquals(7L, dto.getId());
        assertEquals("Suco natural", dto.getNome());
    }

    @Test
    void salvarNaoGravaQuandoAValidacaoFalha() {
        ItemCardapioModel item = item("", "8.00");
        org.mockito.Mockito.doThrow(new NegocioException("Nome do item é obrigatório")).when(validation).validar(item);

        assertThrows(NegocioException.class, () -> service.salvar(item));
        verify(repository, never()).salvar(any());
    }

    @Test
    void duplicidadeDoBancoViraBusinessException() {
        ItemCardapioModel item = item("Marmita", "10.00");
        when(repository.salvar(item)).thenThrow(new DataIntegrityViolationException("unique_item_cardapio_nome"));
        assertThrows(BusinessException.class, () -> service.salvar(item));
    }

    @Test
    void atualizarLancaExcecaoQuandoOItemNaoExiste() {
        when(repository.buscarPorId(9L)).thenReturn(Optional.empty());
        assertThrows(EntidadeNaoEncontradaException.class, () -> service.atualizar(9L, item("X", "1.00")));
        verify(repository, never()).atualizar(any());
    }

    @Test
    void atualizarValidaGravaEReleOItem() {
        ItemCardapioModel existente = item("Marmita", "20.00");
        existente.setId(3L);
        ItemCardapioModel novo = item("Marmita grande", "28.00");
        when(repository.buscarPorId(3L)).thenReturn(Optional.of(existente));

        service.atualizar(3L, novo);

        InOrder ordem = inOrder(validation, repository);
        ordem.verify(validation).validar(novo);
        ordem.verify(repository).atualizar(novo);
        assertEquals(3L, novo.getId());
    }

    @Test
    void toggleStatusLancaExcecaoQuandoOItemNaoExiste() {
        when(repository.buscarPorId(5L)).thenReturn(Optional.empty());
        assertThrows(EntidadeNaoEncontradaException.class, () -> service.toggleStatus(5L));
        verify(repository, never()).toggleStatus(any());
    }

    private ItemCardapioModel item(String nome, String preco) {
        ItemCardapioModel m = new ItemCardapioModel();
        m.setNome(nome);
        m.setPreco(new BigDecimal(preco));
        return m;
    }
}
