package br.com.beneditofogao.business.sessao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GeradorTokenTest {

    private final GeradorToken gerador = new GeradorToken();

    @Test
    void codigoTem43CaracteresDoAlfabetoBase64ParaUrl() {
        String codigo = gerador.novoCodigo();
        assertEquals(43, codigo.length());
        assertTrue(codigo.matches("[A-Za-z0-9_-]{43}"), codigo);
    }

    @Test
    void doisCodigosSeguidosSaoDiferentes() {
        assertNotEquals(gerador.novoCodigo(), gerador.novoCodigo());
    }

    @Test
    void resumoTem64CaracteresHexadecimaisMinusculos() {
        String resumo = gerador.resumo(gerador.novoCodigo());
        assertTrue(resumo.matches("[0-9a-f]{64}"), resumo);
    }

    @Test
    void resumoEIgualParaOMesmoCodigoEDiferenteDoCodigo() {
        String codigo = gerador.novoCodigo();
        assertEquals(gerador.resumo(codigo), gerador.resumo(codigo));
        assertNotEquals(codigo, gerador.resumo(codigo));
        assertNotEquals(gerador.resumo(codigo), gerador.resumo(gerador.novoCodigo()));
    }

    @Test
    void resumoConhecidoDoSha256() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", gerador.resumo("abc"));
    }
}
