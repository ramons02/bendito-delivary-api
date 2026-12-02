package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class LancamentoControllerIT extends LancamentoIntegrationTestBase {

    @Test
    void registraVendaCompletaNoDiaEmAndamento() {
        DiaDTO dia = criarDiaAtual();

        var resposta = registrar(dia.getId(), vendaValida());

        assertEquals(HttpStatus.CREATED, resposta.getStatusCode());
        LancamentoDTO venda = resposta.getBody();
        assertNotNull(venda);
        assertNotNull(venda.getId());
        assertEquals(dia.getId(), venda.getDiaId());
        assertEquals("VENDA", venda.getTipo());
        assertEquals("32.50", venda.getValor());
        assertEquals("WHATSAPP_BALCAO", venda.getCanal());
        assertEquals("DINHEIRO", venda.getFormaPagamento());
        assertEquals("Marmita grande", venda.getDescricao());
        assertNull(venda.getCategoria());
        assertNull(venda.getOrigemRecurso());
        assertEquals("MANUAL", venda.getOrigem());
        assertTrue(venda.isAtivo());
        assertNotNull(venda.getRegistradoEm());
        assertFalse(venda.isEstornado());
        assertNull(venda.getEstornadoEm());

        OffsetDateTime registrado = OffsetDateTime.parse(venda.getRegistradoEm());
        assertEquals(-3 * 3600, registrado.getOffset().getTotalSeconds());
        assertTrue(Duration.between(registrado, OffsetDateTime.now(ZoneId.of("America/Sao_Paulo")))
                .abs().getSeconds() <= 10, "o horário deve ser o do servidor");

        assertEquals(1L, contarLancamentos(dia.getId()));
        assertEquals("32.50", valorDoUltimoLancamento(dia.getId()));
        assertEquals("Marmita grande", descricaoDoUltimoLancamento(dia.getId()));
    }

    @Test
    void aceitaVendaSemDescricao() {
        DiaDTO dia = criarDiaAtual();
        var corpo = vendaValida();
        corpo.remove("descricao");

        var resposta = registrar(dia.getId(), corpo);

        assertEquals(HttpStatus.CREATED, resposta.getStatusCode());
        assertNotNull(resposta.getBody());
        assertNull(resposta.getBody().getDescricao());
        assertNull(descricaoDoUltimoLancamento(dia.getId()));
    }

    @Test
    void descricaoSoComEspacosValeComoAusente() {
        DiaDTO dia = criarDiaAtual();
        var corpo = vendaValida();
        corpo.put("descricao", "   ");

        var resposta = registrar(dia.getId(), corpo);

        assertEquals(HttpStatus.CREATED, resposta.getStatusCode());
        assertNotNull(resposta.getBody());
        assertNull(resposta.getBody().getDescricao());
        assertNull(descricaoDoUltimoLancamento(dia.getId()));
    }

    @Test
    void aceitaOsValoresDeBorda() {
        DiaDTO dia = criarDiaAtual();

        var minimo = vendaValida();
        minimo.put("valor", "0.01");
        var respostaMinimo = registrar(dia.getId(), minimo);

        var maximo = vendaValida();
        maximo.put("valor", "99999.99");
        maximo.put("valorRecebido", "99999.99");
        var respostaMaximo = registrar(dia.getId(), maximo);

        assertEquals(HttpStatus.CREATED, respostaMinimo.getStatusCode());
        assertEquals(HttpStatus.CREATED, respostaMaximo.getStatusCode());
        assertNotNull(respostaMinimo.getBody());
        assertNotNull(respostaMaximo.getBody());
        assertEquals("0.01", respostaMinimo.getBody().getValor());
        assertEquals("99999.99", respostaMaximo.getBody().getValor());
        assertEquals(2L, contarLancamentos(dia.getId()));
    }

    @Test
    void aVendaEntraNosTotaisDoDia() {
        DiaDTO dia = criarDiaAtual();
        registrar(dia.getId(), vendaValida());

        DiaDTO atual = criarDiaAtual();

        assertEquals(1L, atual.getTotalLancamentos());
        assertEquals("32.50", atual.getTotalEntradas());
        assertEquals("0.00", atual.getTotalDespesas());
        assertEquals("0.00", atual.getTotalSangrias());
        assertEquals("32.50", atual.getResultado());
    }
}
