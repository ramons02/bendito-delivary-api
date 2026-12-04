package br.com.beneditofogao.business.cardapio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.math.BigDecimal;
import java.util.List;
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

/** Cadastro e leitura do cardápio, com repositório e validação simulados. */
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
    void criarApararNomeEPrecoAntesDeValidar() {
        when(repository.salvar(any())).thenAnswer(inv -> comId(inv.getArgument(0), 7L));

        ItemCardapioDTO dto = service.criar(new ItemCardapioEntrada("  Suco natural ", " 8 "));

        verify(validation).validar(new ItemCardapioEntrada("Suco natural", "8"));
        assertEquals(7L, dto.getId());
        assertEquals("Suco natural", dto.getNome());
        assertEquals("8.00", dto.getPreco());
    }

    @Test
    void criarTrataTextoVazioComoAusente() {
        doThrow(new FieldValidationException("nome", MensagensCardapio.NOME_OBRIGATORIO))
                .when(validation).validar(any());

        assertThrows(FieldValidationException.class, () -> service.criar(new ItemCardapioEntrada("   ", "")));

        verify(validation).validar(new ItemCardapioEntrada(null, null));
    }

    @Test
    void criarSemCorpoValidaComoCamposAusentes() {
        doThrow(new FieldValidationException("nome", MensagensCardapio.NOME_OBRIGATORIO))
                .when(validation).validar(any());

        assertThrows(FieldValidationException.class, () -> service.criar(null));

        verify(validation).validar(new ItemCardapioEntrada(null, null));
    }

    @Test
    void criarValidaConfereONomeEGravaNessaOrdem() {
        when(repository.salvar(any())).thenAnswer(inv -> comId(inv.getArgument(0), 1L));

        service.criar(new ItemCardapioEntrada("Marmita grande", "28.00"));

        InOrder ordem = inOrder(validation, repository);
        ordem.verify(validation).validar(any());
        ordem.verify(repository).existeNomeIgual("Marmita grande", null);
        ArgumentCaptor<ItemCardapioModel> gravado = ArgumentCaptor.forClass(ItemCardapioModel.class);
        ordem.verify(repository).salvar(gravado.capture());
        assertEquals("Marmita grande", gravado.getValue().getNome());
        assertEquals(new BigDecimal("28.00"), gravado.getValue().getPreco());
    }

    @Test
    void criarNaoConfereNemGravaQuandoAValidacaoFalha() {
        doThrow(new FieldValidationException("preco", MensagensCardapio.PRECO_INVALIDO))
                .when(validation).validar(any());

        assertThrows(FieldValidationException.class, () -> service.criar(new ItemCardapioEntrada("Suco", "abc")));

        verify(repository, never()).existeNomeIgual(anyString(), any());
        verify(repository, never()).salvar(any());
    }

    @Test
    void criarComNomeRepetidoNaoGrava() {
        when(repository.existeNomeIgual(eqNome("MARMITA GRANDE"), isNull())).thenReturn(true);

        var ex = assertThrows(FieldValidationException.class,
                () -> service.criar(new ItemCardapioEntrada("MARMITA GRANDE", "28.00")));

        assertEquals("nome", ex.getField());
        assertEquals(MensagensCardapio.NOME_REPETIDO, ex.getMessage());
        verify(repository, never()).salvar(any());
    }

    @Test
    void violacaoDoIndiceUnicoViraAMesmaRecusaDeNomeRepetido() {
        when(repository.salvar(any())).thenThrow(new DataIntegrityViolationException(
                "duplicate key value violates unique constraint \"unique_item_cardapio_nome\""));

        var ex = assertThrows(FieldValidationException.class,
                () -> service.criar(new ItemCardapioEntrada("Feijoada", "30.00")));

        assertEquals("nome", ex.getField());
        assertEquals(MensagensCardapio.NOME_REPETIDO, ex.getMessage());
    }

    @Test
    void outraViolacaoDoBancoNaoViraNomeRepetido() {
        DataIntegrityViolationException outra = new DataIntegrityViolationException("item_cardapio_preco_teto");
        when(repository.salvar(any())).thenThrow(outra);

        var ex = assertThrows(DataIntegrityViolationException.class,
                () -> service.criar(new ItemCardapioEntrada("Feijoada", "30.00")));

        assertSame(outra, ex);
    }

    @Test
    void listarSemParametroOuComFalseDevolveSoOsAtivos() {
        when(repository.listarTodos()).thenReturn(List.of(item(1L, "Marmita", "20.00", true)));

        assertEquals(1, service.listar(null).size());
        assertEquals("20.00", service.listar("false").get(0).getPreco());
        verify(repository, never()).listarTodosIncluindoInativos();
    }

    @Test
    void listarComTrueDevolveTodos() {
        when(repository.listarTodosIncluindoInativos())
                .thenReturn(List.of(item(1L, "Marmita", "20.00", true), item(2L, "Suco", "8.00", false)));

        assertEquals(2, service.listar("true").size());
        verify(repository, never()).listarTodos();
    }

    @ParameterizedTest
    @ValueSource(strings = {"talvez", "", "TRUE", "1", " true"})
    void listarComOutroValorERecusado(String valor) {
        var ex = assertThrows(FieldValidationException.class, () -> service.listar(valor));

        assertEquals("inativos", ex.getField());
        assertEquals(MensagensCardapio.INATIVOS_INVALIDO, ex.getMessage());
        verifyNoInteractions(repository);
    }

    @Test
    void buscarDevolveOItemComZerosAEsquerda() {
        when(repository.buscarPorId(7L)).thenReturn(Optional.of(item(7L, "Marmita", "28.00", false)));

        ItemCardapioDTO dto = service.buscar("007");

        assertEquals(7L, dto.getId());
        assertEquals("28.00", dto.getPreco());
    }

    @Test
    void buscarInexistenteERecusado() {
        when(repository.buscarPorId(999999L)).thenReturn(Optional.empty());

        var ex = assertThrows(ItemCardapioNaoEncontradoException.class, () -> service.buscar("999999"));

        assertEquals(MensagensCardapio.ITEM_NAO_ENCONTRADO, ex.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "+7", "-1", "7a", " 7", "99999999999999999999", "٧"})
    void buscarComIdForaDoFormatoERecusadoSemConsultar(String id) {
        assertThrows(ItemCardapioNaoEncontradoException.class, () -> service.buscar(id));

        verify(repository, never()).buscarPorId(anyLong());
    }

    private static String eqNome(String nome) {
        return org.mockito.ArgumentMatchers.eq(nome);
    }

    private static ItemCardapioModel comId(ItemCardapioModel m, Long id) {
        m.setId(id);
        m.setAtivo(true);
        return m;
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
