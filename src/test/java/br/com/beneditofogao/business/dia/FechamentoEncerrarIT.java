package br.com.beneditofogao.business.dia;

import static br.com.beneditofogao.business.dia.FechamentoMensagens.comCampo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;

class FechamentoEncerrarIT extends DiaIntegrationTestBase {

    @Test
    void encerraComOsQuatroValoresENovoDiaSemEles() {
        DiaDTO dia = diaDoExemplo();
        String id = dia.getId().toString();

        ResponseEntity<Map> resposta = encerrarCom(corpo("diaId", id, "valorContado", "80.00",
                "trocoInicial", "20.00", "valorEsperado", "75.00"));

        assertEquals(200, resposta.getStatusCode().value());
        Map encerrado = (Map) resposta.getBody().get("diaEncerrado");
        assertEquals("20.00", encerrado.get("trocoInicial"));
        assertEquals("75.00", encerrado.get("valorEsperado"));
        assertEquals("80.00", encerrado.get("valorContado"));
        assertEquals("5.00", encerrado.get("diferenca"));
        assertEquals("SOBRA", encerrado.get("situacao"));
        Map novo = (Map) resposta.getBody().get("diaEmAndamento");
        assertFalse(novo.containsKey("valorContado"));
        assertFalse(novo.containsKey("situacao"));

        assertEquals(List.of("20.00", "75.00", "80.00", "5.00"), valoresConferenciaDoDia(dia.getId()));
        Long novoId = ((Number) novo.get("id")).longValue();
        assertEquals(Arrays.asList(null, null, null, null), valoresConferenciaDoDia(novoId));
    }

    @Test
    void corpoSoComDiaIdOuSemEsperadoERecusado() {
        String id = diaDoExemplo().getId().toString();

        ResponseEntity<Map> soDiaId = encerrarCom(corpo("diaId", id));
        assertEquals(400, soDiaId.getStatusCode().value());
        assertEquals(comCampo("valorContado", FechamentoMensagens.VALOR_CONTADO_INVALIDO),
                soDiaId.getBody().get("message"));

        ResponseEntity<Map> semEsperado = encerrarCom(corpo("diaId", id, "valorContado", "10"));
        assertEquals(400, semEsperado.getStatusCode().value());
        assertEquals(comCampo("valorEsperado", FechamentoMensagens.VALOR_ESPERADO_INVALIDO),
                semEsperado.getBody().get("message"));
        assertEquals("EM_ANDAMENTO", estadoDoDia(Long.valueOf(id)));
    }

    @Test
    void campoInvalidoAntesDoDiaInexistente() {
        criarDiaAtual();
        ResponseEntity<Map> resposta = encerrarCom(corpo("diaId", "999", "valorContado", "abc",
                "valorEsperado", "0"));
        assertEquals(400, resposta.getStatusCode().value());
        ResponseEntity<Map> inexistente = encerrarCom(corpo("diaId", "999", "valorContado", "1",
                "valorEsperado", "0"));
        assertEquals(404, inexistente.getStatusCode().value());
    }

    @Test
    void diaSemMovimentacoesNaoGravaNada() {
        DiaDTO dia = criarDiaAtual();
        ResponseEntity<Map> resposta = encerrarCom(corpo("diaId", dia.getId().toString(), "valorContado", "0",
                "valorEsperado", "0.00"));
        assertEquals(422, resposta.getStatusCode().value());
        assertEquals(DiaMensagens.DIA_SEM_MOVIMENTACOES, resposta.getBody().get("mensagem"));
        assertEquals("EM_ANDAMENTO", estadoDoDia(dia.getId()));
        assertEquals(Arrays.asList(null, null, null, null), valoresConferenciaDoDia(dia.getId()));
        assertEquals(1L, contarDias());
    }

    @Test
    void restricaoRecusaValoresDeConferenciaNoDiaEmAndamento() {
        DiaDTO dia = criarDiaAtual();
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("UPDATE dia SET valor_contado = 10 WHERE id = ?", dia.getId()));
    }

    @Test
    void historicoContinuaListandoEValoresNaoMudamDepois() {
        DiaDTO dia = diaDoExemplo();
        String id = dia.getId().toString();
        encerrarCom(corpo("diaId", id, "valorContado", "80", "trocoInicial", "20", "valorEsperado", "75"));

        assertEquals(dia.getId(), historico().getBody().itens().get(0).getId());

        conferir(corpo("diaId", id, "valorContado", "1"));
        encerrarCom(corpo("diaId", id, "valorContado", "1", "valorEsperado", "55"));
        registrarVenda(dia.getId(), "10.00", "DINHEIRO");

        assertEquals(List.of("20.00", "75.00", "80.00", "5.00"), valoresConferenciaDoDia(dia.getId()));
    }
}
