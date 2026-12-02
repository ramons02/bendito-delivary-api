package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class DiaControllerIT extends DiaIntegrationTestBase {

    @Test
    void encerrarDiaComMovimentacoesEncerraECriaODiaNovo() {
        DiaDTO dia = criarDiaAtual();
        lancar(dia.getId(), "VENDA", "100.00");
        lancar(dia.getId(), "SAIDA", "30.00");

        var resposta = encerrar(dia.getId().toString());

        assertEquals(HttpStatus.OK, resposta.getStatusCode());
        EncerramentoDiaDTO corpo = resposta.getBody();
        assertNotNull(corpo);

        DiaDTO encerrado = corpo.diaEncerrado();
        assertEquals(dia.getId(), encerrado.getId());
        assertEquals(dia.getDataInicio(), encerrado.getDataInicio());
        assertEquals(dia.getHoraInicio(), encerrado.getHoraInicio());
        assertEquals("ENCERRADO", encerrado.getEstado());
        assertNotNull(encerrado.getEncerradoEm());
        assertEquals(2L, encerrado.getTotalLancamentos());

        DiaDTO novo = corpo.diaEmAndamento();
        assertNotNull(novo.getId());
        assertEquals("EM_ANDAMENTO", novo.getEstado());
        assertEquals(0L, novo.getTotalLancamentos());
        assertEquals("0.00", novo.getTotalEntradas());
        assertEquals("0.00", novo.getTotalDespesas());
        assertEquals("0.00", novo.getTotalSangrias());
        assertEquals("0.00", novo.getResultado());
        assertFalse(novo.isIniciadoEmDataAnterior());

        assertEquals("ENCERRADO", estadoDoDia(dia.getId()));
        assertNotNull(encerradoEmDoDia(dia.getId()));
        assertEquals("EM_ANDAMENTO", estadoDoDia(novo.getId()));
        assertNull(encerradoEmDoDia(novo.getId()));
        assertEquals(2L, contarDias());
        assertEquals(1L, contarDiasEmAndamento());
    }

    @Test
    void depoisDoEncerramentoODiaAtualEONovoDia() {
        DiaDTO dia = criarDiaAtual();
        lancar(dia.getId(), "VENDA", "10.00");

        DiaDTO novo = encerrar(dia.getId().toString()).getBody().diaEmAndamento();

        DiaDTO atual = criarDiaAtual();

        assertEquals(novo.getId(), atual.getId());
        assertEquals("EM_ANDAMENTO", atual.getEstado());
        assertEquals(0L, atual.getTotalLancamentos());
    }

    @Test
    void encerraODiaSoComMovimentacoesEstornadas() {
        DiaDTO dia = criarDiaAtual();
        Long venda = idDe(registrarVenda(dia.getId(), "40.00", "PIX"));
        assertEquals(200, estornar(dia.getId(), venda).getStatusCode().value());

        var resposta = encerrar(dia.getId().toString());

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals("ENCERRADO", estadoDoDia(dia.getId()));
        DiaDTO encerrado = historico().getBody().itens().get(0);
        assertEquals(1L, encerrado.getTotalLancamentos());
        assertEquals("0.00", encerrado.getTotalEntradas());
        assertEquals("0.00", encerrado.getResultado());
    }

    @Test
    void recusaEncerrarDiaSemMovimentacoes() {
        DiaDTO dia = criarDiaAtual();

        var resposta = encerrarComErro(dia.getId().toString());

        assertEquals(422, resposta.getStatusCode().value());
        assertNotNull(resposta.getBody());
        assertEquals(DiaMensagens.DIA_SEM_MOVIMENTACOES, resposta.getBody().get("mensagem"));
        assertEquals("EM_ANDAMENTO", estadoDoDia(dia.getId()));
        assertNull(encerradoEmDoDia(dia.getId()));
        assertEquals(1L, contarDias());
    }

    @Test
    void recusaEncerramentoComCorpoVazio() {
        criarDiaAtual();

        var resposta = restTemplate.postForEntity(url(ENCERRAR), Map.of(), Map.class);

        assertEquals(HttpStatus.BAD_REQUEST, resposta.getStatusCode());
        assertNotNull(resposta.getBody());
        assertEquals("[diaId] " + DiaMensagens.DIA_ID_OBRIGATORIO,
                resposta.getBody().get("message"));
    }

    @Test
    void recusaEncerramentoSemCorpo() {
        criarDiaAtual();

        var resposta = encerrarSemCorpo();

        assertEquals(HttpStatus.BAD_REQUEST, resposta.getStatusCode());
        assertNotNull(resposta.getBody());
        assertEquals("[diaId] " + DiaMensagens.DIA_ID_OBRIGATORIO,
                resposta.getBody().get("message"));
    }
}
