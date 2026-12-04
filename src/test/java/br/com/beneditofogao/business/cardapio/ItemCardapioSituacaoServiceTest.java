package br.com.beneditofogao.business.cardapio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Inativar e reativar, com repositório simulado. */
@ExtendWith(MockitoExtension.class)
class ItemCardapioSituacaoServiceTest {

    @Mock IItemCardapioRepository repository;
    @Mock IItemCardapioValidation validation;

    ItemCardapioService service;

    @BeforeEach
    void preparar() {
        service = new ItemCardapioService(repository, new ItemCardapioMapper(), validation);
    }

    @Test
    void inativarGravaFalseEDevolveOItemRelido() {
        when(repository.buscarPorId(4L))
                .thenReturn(Optional.of(item(4L, true)))
                .thenReturn(Optional.of(item(4L, false)));

        ItemCardapioDTO dto = service.inativar("4");

        InOrder ordem = inOrder(repository);
        ordem.verify(repository).buscarPorId(4L);
        ordem.verify(repository).definirAtivo(4L, false);
        ordem.verify(repository).buscarPorId(4L);
        assertFalse(dto.isAtivo());
        assertEquals("Refrigerante lata", dto.getNome());
        assertEquals("6.00", dto.getPreco());
    }

    @Test
    void reativarGravaTrueEDevolveOItemRelido() {
        when(repository.buscarPorId(4L))
                .thenReturn(Optional.of(item(4L, false)))
                .thenReturn(Optional.of(item(4L, true)));

        ItemCardapioDTO dto = service.reativar("004");

        verify(repository).definirAtivo(4L, true);
        assertTrue(dto.isAtivo());
    }

    @Test
    void repetirAAcaoNaoEErro() {
        when(repository.buscarPorId(4L)).thenReturn(Optional.of(item(4L, false)));
        assertFalse(service.inativar("4").isAtivo());
        assertFalse(service.inativar("4").isAtivo());
        verify(repository, times(2)).definirAtivo(4L, false);

        when(repository.buscarPorId(5L)).thenReturn(Optional.of(item(5L, true)));
        assertTrue(service.reativar("5").isAtivo());
        assertTrue(service.reativar("5").isAtivo());
        verify(repository, times(2)).definirAtivo(5L, true);
    }

    @Test
    void itemInexistenteERecusadoSemGravar() {
        when(repository.buscarPorId(999999L)).thenReturn(Optional.empty());

        assertNaoEncontrado(service::inativar, "999999");
        assertNaoEncontrado(service::reativar, "999999");
        verify(repository, never()).definirAtivo(anyLong(), anyBoolean());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "+7", "-1", "7a", "99999999999999999999"})
    void idForaDoFormatoERecusadoSemConsultarNemGravar(String id) {
        assertNaoEncontrado(service::inativar, id);
        assertNaoEncontrado(service::reativar, id);
        verify(repository, never()).buscarPorId(anyLong());
        verify(repository, never()).definirAtivo(anyLong(), anyBoolean());
    }

    @Test
    void aSituacaoNaoMexeEmNomeNemPreco() {
        when(repository.buscarPorId(4L)).thenReturn(Optional.of(item(4L, true)));

        service.inativar("4");

        verify(repository, never()).atualizar(any());
        verify(repository, never()).toggleStatus(anyLong());
        verify(repository, never()).deletar(anyLong());
    }

    private static void assertNaoEncontrado(Function<String, ItemCardapioDTO> acao, String id) {
        var ex = assertThrows(ItemCardapioNaoEncontradoException.class, () -> acao.apply(id));
        assertEquals(MensagensCardapio.ITEM_NAO_ENCONTRADO, ex.getMessage());
    }

    private static ItemCardapioModel item(Long id, boolean ativo) {
        ItemCardapioModel m = new ItemCardapioModel();
        m.setId(id);
        m.setNome("Refrigerante lata");
        m.setPreco(new BigDecimal("6.00"));
        m.setAtivo(ativo);
        return m;
    }
}
