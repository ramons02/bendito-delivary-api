package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import br.com.beneditofogao.business.dia.DiaDTO;
import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpStatus;

class LancamentoPersistenciaIT extends LancamentoIntegrationTestBase {

    @Test
    void aVendaContinuaNoDiaDepoisDeUmaNovaLeituraDaAplicacao() {
        DiaDTO dia = criarDiaAtual();
        var resposta = registrar(dia.getId(), vendaValida());
        assertEquals(HttpStatus.CREATED, resposta.getStatusCode());
        assertNotNull(resposta.getBody());
        assertFalse(resposta.getBody().isEstornado());
        assertNull(resposta.getBody().getEstornadoEm());

        // Um cliente novo, sem estado da requisição anterior e com a mesma sessão, lê o mesmo banco.
        TestRestTemplate novoCliente = comCookie(codigoSessao);
        DiaDTO depois = novoCliente.getForEntity(url(ATUAL), DiaDTO.class).getBody();

        assertNotNull(depois);
        assertEquals(dia.getId(), depois.getId());
        assertEquals(1L, depois.getTotalLancamentos());
        assertEquals("32.50", depois.getTotalEntradas());
        assertEquals(1L, contarLancamentos(dia.getId()));
        assertEquals("Marmita grande", descricaoDoUltimoLancamento(dia.getId()));
    }
}
