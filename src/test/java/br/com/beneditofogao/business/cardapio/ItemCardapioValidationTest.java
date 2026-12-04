package br.com.beneditofogao.business.cardapio;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** A validação recebe a entrada já normalizada pelo serviço: pontas aparadas e vazio como nulo. */
class ItemCardapioValidationTest {

    private final ItemCardapioValidation validation = new ItemCardapioValidation();

    @Test
    void itemValidoNaoERecusado() {
        assertDoesNotThrow(() -> validation.validar(new ItemCardapioEntrada("Marmita grande", "28.00")));
        assertDoesNotThrow(() -> validation.validar(new ItemCardapioEntrada("Suco", "8")));
        assertDoesNotThrow(() -> validation.validar(new ItemCardapioEntrada("Suco", "8.")));
        assertDoesNotThrow(() -> validation.validar(new ItemCardapioEntrada("Suco", "8.5")));
    }

    @Test
    void nomeNuloOuVazioERecusado() {
        assertRecusa(new ItemCardapioEntrada(null, "28.00"), "nome", MensagensCardapio.NOME_OBRIGATORIO);
        assertRecusa(new ItemCardapioEntrada("", "28.00"), "nome", MensagensCardapio.NOME_OBRIGATORIO);
    }

    @Test
    void nomeDeSessentaCaracteresEAceitoEDeSessentaEUmERecusado() {
        assertDoesNotThrow(() -> validation.validar(new ItemCardapioEntrada("a".repeat(60), "1.00")));
        assertRecusa(new ItemCardapioEntrada("a".repeat(61), "1.00"), "nome", MensagensCardapio.NOME_LONGO);
    }

    @Test
    void nomeEContadoEmPontosDeCodigo() {
        // Sessenta caracteres fora do plano básico ocupam 120 unidades de UTF-16 e cabem na coluna.
        String sessenta = "𝐀".repeat(60);
        assertEquals(120, sessenta.length());
        assertDoesNotThrow(() -> validation.validar(new ItemCardapioEntrada(sessenta, "1.00")));
        assertRecusa(new ItemCardapioEntrada(sessenta + "a", "1.00"), "nome", MensagensCardapio.NOME_LONGO);
    }

    @Test
    void precoNuloERecusado() {
        assertRecusa(new ItemCardapioEntrada("Suco", null), "preco", MensagensCardapio.PRECO_INVALIDO);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "1e3", "+5", "5,00", ".5", "-", "5.0.0", "R$ 5"})
    void precoForaDoFormatoERecusado(String preco) {
        assertRecusa(new ItemCardapioEntrada("Suco", preco), "preco", MensagensCardapio.PRECO_INVALIDO);
    }

    @Test
    void precoComMaisDeDuasCasasERecusado() {
        assertRecusa(new ItemCardapioEntrada("Suco", "10.555"), "preco", MensagensCardapio.PRECO_CASAS_DECIMAIS);
        assertRecusa(new ItemCardapioEntrada("Suco", "-0.001"), "preco", MensagensCardapio.PRECO_CASAS_DECIMAIS);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-5.00"})
    void precoMenorOuIgualAZeroERecusado(String preco) {
        assertRecusa(new ItemCardapioEntrada("Suco", preco), "preco", MensagensCardapio.PRECO_MAIOR_QUE_ZERO);
    }

    @Test
    void precoAcimaDoTetoERecusadoENoTetoEAceito() {
        assertRecusa(new ItemCardapioEntrada("Suco", "100000.00"), "preco", MensagensCardapio.PRECO_ACIMA_DO_LIMITE);
        assertDoesNotThrow(() -> validation.validar(new ItemCardapioEntrada("Suco", "99999.99")));
    }

    @Test
    void nomeEPrecoInvalidosJuntosDevolvemSoONome() {
        assertRecusa(new ItemCardapioEntrada(null, "abc"), "nome", MensagensCardapio.NOME_OBRIGATORIO);
    }

    private void assertRecusa(ItemCardapioEntrada entrada, String campo, String mensagem) {
        var ex = assertThrows(FieldValidationException.class, () -> validation.validar(entrada));
        assertEquals(campo, ex.getField());
        assertEquals(mensagem, ex.getMessage());
    }
}
