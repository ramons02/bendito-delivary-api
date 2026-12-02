package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class DiaAbaDesatualizadaRegressaoIT extends DiaIntegrationTestBase {

    @Test
    void abaComODiaAntigoNaoEncerraODiaNovo() {
        DiaDTO diaA = criarDiaAtual();
        lancar(diaA.getId(), "VENDA", "40.00");
        EncerramentoDiaDTO transicao = encerrar(diaA.getId().toString()).getBody();
        assertNotNull(transicao);
        DiaDTO diaB = transicao.diaEmAndamento();
        lancar(diaB.getId(), "VENDA", "25.00");

        var resposta = encerrarComErro(diaA.getId().toString());

        assertEquals(422, resposta.getStatusCode().value());
        assertNotNull(resposta.getBody());
        assertEquals(DiaMensagens.DIA_JA_ENCERRADO, resposta.getBody().get("mensagem"));

        assertEquals("EM_ANDAMENTO", estadoDoDia(diaB.getId()));
        assertNull(encerradoEmDoDia(diaB.getId()));
        assertEquals(1L, contarDiasEmAndamento());
        assertEquals(2L, contarDias());
        assertEquals(1L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM lancamento WHERE dia_id = ?", Long.class, diaB.getId()));
    }

    @Test
    void duasTentativasComODiaAntigoRecusamAsDuasVezes() {
        DiaDTO diaA = criarDiaAtual();
        lancar(diaA.getId(), "VENDA", "40.00");
        DiaDTO diaB = encerrar(diaA.getId().toString()).getBody().diaEmAndamento();

        for (int i = 0; i < 2; i++) {
            var resposta = encerrarComErro(diaA.getId().toString());
            assertEquals(422, resposta.getStatusCode().value());
            assertEquals(DiaMensagens.DIA_JA_ENCERRADO, resposta.getBody().get("mensagem"));
        }

        assertEquals(diaB.getId(), criarDiaAtual().getId());
        assertEquals(2L, contarDias());
    }
}
