package br.com.beneditofogao.business.cardapio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

/** Alteração de um item, com repositório e validação simulados. */
@ExtendWith(MockitoExtension.class)
class ItemCardapioEdicaoServiceTest {

    @Mock IItemCardapioRepository repository;
    @Mock IItemCardapioValidation validation;

    ItemCardapioService service;

    @BeforeEach
    void preparar() {
        service = new ItemCardapioService(repository, new ItemCardapioMapper(), validation);
    }

    @Test
    void normalizaValidaConfereOItemConfereONomeEGravaNessaOrdem() {
        when(repository.buscarPorId(3L))
                .thenReturn(Optional.of(item(3L, "Suco natural", "8.00", true)))
                .thenReturn(Optional.of(item(3L, "Suco de cupuaçu", "9.50", true)));

        ItemCardapioDTO dto = service.atualizar("3", new ItemCardapioEntrada(" Suco de cupuaçu  ", " 9.5 "));

        InOrder ordem = inOrder(validation, repository);
        ordem.verify(validation).validar(new ItemCardapioEntrada("Suco de cupuaçu", "9.5"));
        ordem.verify(repository).buscarPorId(3L);
        ordem.verify(repository).existeNomeIgual("Suco de cupuaçu", 3L);
        ArgumentCaptor<ItemCardapioModel> gravado = ArgumentCaptor.forClass(ItemCardapioModel.class);
        ordem.verify(repository).atualizar(gravado.capture());
        ordem.verify(repository).buscarPorId(3L);
        assertEquals(3L, gravado.getValue().getId());
        assertEquals("Suco de cupuaçu", gravado.getValue().getNome());
        assertEquals(new BigDecimal("9.50"), gravado.getValue().getPreco());
        assertEquals("Suco de cupuaçu", dto.getNome());
        assertEquals("9.50", dto.getPreco());
    }

    @Test
    void corpoInvalidoComIdInexistenteDevolveARecusaDeCampo() {
        doThrow(new FieldValidationException("preco", MensagensCardapio.PRECO_MAIOR_QUE_ZERO))
                .when(validation).validar(any());

        var ex = assertThrows(FieldValidationException.class,
                () -> service.atualizar("999999", new ItemCardapioEntrada("Suco", "0")));

        assertEquals("preco", ex.getField());
        verify(repository, never()).buscarPorId(anyLong());
        verify(repository, never()).atualizar(any());
    }

    @Test
    void itemInexistenteERecusadoSemGravar() {
        when(repository.buscarPorId(999999L)).thenReturn(Optional.empty());

        var ex = assertThrows(ItemCardapioNaoEncontradoException.class,
                () -> service.atualizar("999999", new ItemCardapioEntrada("Suco", "8.00")));

        assertEquals(MensagensCardapio.ITEM_NAO_ENCONTRADO, ex.getMessage());
        verify(repository, never()).existeNomeIgual(anyString(), any());
        verify(repository, never()).atualizar(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "+7", "-1", "7a", "99999999999999999999"})
    void idForaDoFormatoERecusadoSemConsultarNemGravar(String id) {
        assertThrows(ItemCardapioNaoEncontradoException.class,
                () -> service.atualizar(id, new ItemCardapioEntrada("Suco", "8.00")));

        verify(repository, never()).buscarPorId(anyLong());
        verify(repository, never()).atualizar(any());
    }

    @Test
    void nomeDeOutroItemERecusadoSemGravar() {
        when(repository.buscarPorId(3L)).thenReturn(Optional.of(item(3L, "Suco natural", "8.00", true)));
        when(repository.existeNomeIgual("Marmita grande", 3L)).thenReturn(true);

        var ex = assertThrows(FieldValidationException.class,
                () -> service.atualizar("3", new ItemCardapioEntrada("Marmita grande", "8.00")));

        assertEquals("nome", ex.getField());
        assertEquals(MensagensCardapio.NOME_REPETIDO, ex.getMessage());
        verify(repository, never()).atualizar(any());
    }

    @Test
    void violacaoDoIndiceViraARecusaDeNomeRepetido() {
        when(repository.buscarPorId(3L)).thenReturn(Optional.of(item(3L, "Suco natural", "8.00", true)));
        doThrow(new DataIntegrityViolationException("unique_item_cardapio_nome")).when(repository).atualizar(any());

        var ex = assertThrows(FieldValidationException.class,
                () -> service.atualizar("3", new ItemCardapioEntrada("Feijoada", "30.00")));

        assertEquals(MensagensCardapio.NOME_REPETIDO, ex.getMessage());
    }

    @Test
    void aSituacaoDoItemNaoEGravadaNaAlteracao() {
        when(repository.buscarPorId(3L))
                .thenReturn(Optional.of(item(3L, "Suco natural", "8.00", false)));

        ItemCardapioDTO dto = service.atualizar("3", new ItemCardapioEntrada("Suco", "8.00"));

        verify(repository, never()).toggleStatus(anyLong());
        verify(repository, never()).deletar(anyLong());
        verify(repository, never()).salvar(any());
        assertEquals(false, dto.isAtivo());
    }

    private static ItemCardapioModel item(Long id, String nome, String preco, boolean ativo) {
        ItemCardapioModel m = new ItemCardapioModel();
        m.setId(id);
        m.setNome(nome);
        m.setPreco(new BigDecimal(preco));
        m.setAtivo(ativo);
        return m;
    }
}
