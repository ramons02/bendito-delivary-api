package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class DiaNaoEncontradoIT extends DiaIntegrationTestBase {

    @Test
    void diaInexistenteRespondeDiaNaoEncontradoMesmoSemDiaEmAndamento() {
        var resposta = encerrarComErro("999");

        assertEquals(HttpStatus.NOT_FOUND, resposta.getStatusCode());
        assertNotNull(resposta.getBody());
        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, resposta.getBody().get("mensagem"));
        assertEquals(0L, contarDias());
    }

    @Test
    void diaComFormatoInvalidoRespondeDiaNaoEncontrado() {
        var resposta = encerrarComErro("abc");

        assertEquals(HttpStatus.NOT_FOUND, resposta.getStatusCode());
        assertNotNull(resposta.getBody());
        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, resposta.getBody().get("mensagem"));
    }

    @Test
    void diaInexistenteNaoMudaODiaEmAndamento() {
        DiaDTO dia = criarDiaAtual();

        var resposta = encerrarComErro("999");

        assertEquals(HttpStatus.NOT_FOUND, resposta.getStatusCode());
        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, resposta.getBody().get("mensagem"));
        assertEquals(1L, contarDias());
        assertEquals(dia.getId(), criarDiaAtual().getId());
        assertEquals("EM_ANDAMENTO", estadoDoDia(dia.getId()));
        assertNull(encerradoEmDoDia(dia.getId()));
    }

    @Test
    void semDiaEmAndamentoRespondeMensagemPropria() {
        Long encerradoId = jdbc.queryForObject("""
                INSERT INTO dia (data_inicio, hora_inicio, estado, encerrado_em, data_hora_criacao, ativo)
                VALUES (CURRENT_DATE, TIME '08:00', 'ENCERRADO', now(), now(), true)
                RETURNING id
                """, Long.class);

        var resposta = encerrarComErro(encerradoId.toString());

        assertEquals(HttpStatus.NOT_FOUND, resposta.getStatusCode());
        assertNotNull(resposta.getBody());
        assertEquals(DiaMensagens.SEM_DIA_EM_ANDAMENTO, resposta.getBody().get("mensagem"));
        assertEquals(1L, contarDias());
    }

    @Test
    void diaIdEmBrancoRespondeCampoObrigatorio() {
        criarDiaAtual();

        var resposta = encerrarComErro("   ");

        assertEquals(HttpStatus.BAD_REQUEST, resposta.getStatusCode());
        assertNotNull(resposta.getBody());
        assertEquals("[diaId] " + DiaMensagens.DIA_ID_OBRIGATORIO,
                resposta.getBody().get("message"));
    }
}
