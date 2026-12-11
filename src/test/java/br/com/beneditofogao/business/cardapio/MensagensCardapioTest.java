package br.com.beneditofogao.business.cardapio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import br.com.beneditofogao.core.exceptions.GlobalExceptionHandler;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** Mensagens fixas do cardápio contra a tabela de respostas de erro do contrato. */
class MensagensCardapioTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void asMensagensDeCampoSaemComOPrefixoDoCampoComoNoContrato() {
        assertDevolvido("[nome] Informe o nome do item.", "nome", MensagensCardapio.NOME_OBRIGATORIO);
        assertDevolvido("[nome] O nome do item deve ter no máximo 60 caracteres.",
                "nome", MensagensCardapio.NOME_LONGO);
        assertDevolvido("[nome] Já existe um item com esse nome.", "nome", MensagensCardapio.NOME_REPETIDO);
        assertDevolvido("[preco] Informe um preço válido, em reais.", "preco", MensagensCardapio.PRECO_INVALIDO);
        assertDevolvido("[preco] Use no máximo duas casas decimais.",
                "preco", MensagensCardapio.PRECO_CASAS_DECIMAIS);
        assertDevolvido("[preco] Informe um preço maior que zero.",
                "preco", MensagensCardapio.PRECO_MAIOR_QUE_ZERO);
        assertDevolvido("[preco] O preço deve ser de no máximo R$ 99.999,99.",
                "preco", MensagensCardapio.PRECO_ACIMA_DO_LIMITE);
        assertDevolvido("[inativos] Informe true ou false.", "inativos", MensagensCardapio.INATIVOS_INVALIDO);
    }

    @Test
    void osCamposSaoOsNomesDoCorpoEDoParametro() {
        assertEquals("nome", MensagensCardapio.CAMPO_NOME);
        assertEquals("preco", MensagensCardapio.CAMPO_PRECO);
        assertEquals("inativos", MensagensCardapio.CAMPO_INATIVOS);
    }

    @Test
    void oItemNaoEncontradoSaiComOTextoFixoEm404() {
        assertEquals("Item do cardápio não encontrado.", MensagensCardapio.ITEM_NAO_ENCONTRADO);
        var resposta = handler.handleNotFound(new ItemCardapioNaoEncontradoException());
        assertEquals(404, resposta.getStatusCode().value());
        assertEquals("Item do cardápio não encontrado.", resposta.getBody().getMensagem());
    }

    @Test
    void saoNoveMensagens() {
        long mensagens = Arrays.stream(MensagensCardapio.class.getDeclaredFields())
                .filter(c -> Modifier.isStatic(c.getModifiers()) && c.getType() == String.class)
                .map(Field::getName)
                .filter(nome -> !nome.startsWith("CAMPO_"))
                .count();
        assertEquals(9, mensagens);
    }

    private void assertDevolvido(String esperado, String campo, String mensagem) {
        var resposta = handler.handleFieldValidation(new FieldValidationException(campo, mensagem));
        assertEquals(400, resposta.getStatusCode().value());
        assertEquals(esperado, resposta.getBody().getMessage());
    }
}
