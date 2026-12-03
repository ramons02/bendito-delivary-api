package br.com.beneditofogao.business.dia;

import static br.com.beneditofogao.business.dia.FechamentoMensagens.comCampo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

class FechamentoConferirIT extends DiaIntegrationTestBase {

    private void confere(ResponseEntity<Map> resposta, String esperado, String diferenca, String situacao) {
        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(esperado, resposta.getBody().get("valorEsperado"));
        assertEquals(diferenca, resposta.getBody().get("diferenca"));
        assertEquals(situacao, resposta.getBody().get("situacao"));
    }

    private void recusaCampo(ResponseEntity<Map> resposta, String campo, String mensagem) {
        assertEquals(400, resposta.getStatusCode().value());
        assertEquals(comCampo(campo, mensagem), resposta.getBody().get("message"));
        assertFalse(resposta.getBody().containsKey("valorEsperado"));
    }

    @Test
    void sobraFaltaEExatoNoDiaDoExemplo() {
        String id = diaDoExemplo().getId().toString();

        ResponseEntity<Map> sobra = conferir(corpo("diaId", id, "valorContado", "80.00", "trocoInicial", "20.00"));
        confere(sobra, "75.00", "5.00", "SOBRA");
        assertEquals(Long.valueOf(id), ((Number) sobra.getBody().get("diaId")).longValue());
        assertEquals("20.00", sobra.getBody().get("trocoInicial"));
        assertEquals("80.00", sobra.getBody().get("valorContado"));

        confere(conferir(corpo("diaId", id, "valorContado", "70", "trocoInicial", "20")), "75.00", "-5.00", "FALTA");
        confere(conferir(corpo("diaId", id, "valorContado", "75.00", "trocoInicial", "20.00")), "75.00", "0.00",
                "EXATO");
    }

    @Test
    void trocoAusenteNuloVazioOuSoEspacosValeZero() {
        String id = diaDoExemplo().getId().toString();
        for (String troco : Arrays.asList(null, "", "  ")) {
            var corpo = corpo("diaId", id, "valorContado", "55.00");
            if (troco != null) {
                corpo.put("trocoInicial", troco);
            }
            ResponseEntity<Map> resposta = conferir(corpo);
            confere(resposta, "55.00", "0.00", "EXATO");
            assertEquals("0.00", resposta.getBody().get("trocoInicial"));
        }
        String nulo = "{\"diaId\":\"" + id + "\",\"valorContado\":\"55\",\"trocoInicial\":null}";
        var cabecalhos = new org.springframework.http.HttpHeaders();
        cabecalhos.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
        ResponseEntity<Map> resposta = restTemplate.postForEntity(url(FechamentoTesteApoio.CONFERIR),
                new org.springframework.http.HttpEntity<>(nulo, cabecalhos), Map.class);
        assertEquals("0.00", resposta.getBody().get("trocoInicial"));
    }

    @Test
    void contadoZeroEAceito() {
        String id = diaDoExemplo().getId().toString();
        confere(conferir(corpo("diaId", id, "valorContado", "0")), "55.00", "-55.00", "FALTA");
    }

    @Test
    void cadaMensagemFixaDeCampo() {
        String id = diaDoExemplo().getId().toString();
        recusaCampo(conferir(corpo("diaId", id)), "valorContado", FechamentoMensagens.VALOR_CONTADO_INVALIDO);
        recusaCampo(conferir(corpo("diaId", id, "valorContado", "-1")), "valorContado",
                FechamentoMensagens.VALOR_CONTADO_INVALIDO);
        recusaCampo(conferir(corpo("diaId", id, "valorContado", "1.555")), "valorContado",
                FechamentoMensagens.VALOR_CONTADO_CASAS);
        recusaCampo(conferir(corpo("diaId", id, "valorContado", "1000000")), "valorContado",
                FechamentoMensagens.VALOR_CONTADO_TETO);
        recusaCampo(conferir(corpo("diaId", id, "valorContado", "1", "trocoInicial", "abc")), "trocoInicial",
                FechamentoMensagens.TROCO_INICIAL_INVALIDO);
        recusaCampo(conferir(corpo("diaId", id, "valorContado", "1", "trocoInicial", "1.555")), "trocoInicial",
                FechamentoMensagens.TROCO_INICIAL_CASAS);
        recusaCampo(conferir(corpo("diaId", id, "valorContado", "1", "trocoInicial", "1000000")), "trocoInicial",
                FechamentoMensagens.TROCO_INICIAL_TETO);
    }

    @Test
    void campoInvalidoAntesDoDiaInexistente() {
        criarDiaAtual();
        recusaCampo(conferir(corpo("diaId", "999", "valorContado", "abc")), "valorContado",
                FechamentoMensagens.VALOR_CONTADO_INVALIDO);
    }

    @Test
    void diaInexistenteOuNaoNumerico() {
        criarDiaAtual();
        for (String id : new String[] {"999", "abc"}) {
            ResponseEntity<Map> resposta = conferir(corpo("diaId", id, "valorContado", "10"));
            assertEquals(404, resposta.getStatusCode().value());
            assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, resposta.getBody().get("mensagem"));
        }
    }

    @Test
    void semDiaIdRespondeCampoObrigatorio() {
        ResponseEntity<Map> resposta = conferir(corpo("valorContado", "10"));
        assertEquals(400, resposta.getStatusCode().value());
        assertEquals("[diaId] " + DiaMensagens.DIA_ID_OBRIGATORIO, resposta.getBody().get("message"));
    }

    @Test
    void diaJaEncerradoESemMovimentacoes() {
        DiaDTO dia = diaDoExemplo();
        encerrar(dia.getId().toString());

        ResponseEntity<Map> encerrado = conferir(corpo("diaId", dia.getId().toString(), "valorContado", "10"));
        assertEquals(422, encerrado.getStatusCode().value());
        assertEquals(DiaMensagens.DIA_JA_ENCERRADO, encerrado.getBody().get("mensagem"));

        DiaDTO novo = criarDiaAtual();
        ResponseEntity<Map> vazio = conferir(corpo("diaId", novo.getId().toString(), "valorContado", "10"));
        assertEquals(422, vazio.getStatusCode().value());
        assertEquals(DiaMensagens.DIA_SEM_MOVIMENTACOES, vazio.getBody().get("mensagem"));
    }

    @Test
    void valorEsperadoNoCorpoEIgnorado() {
        String id = diaDoExemplo().getId().toString();
        confere(conferir(corpo("diaId", id, "valorContado", "55", "valorEsperado", "abc")), "55.00", "0.00",
                "EXATO");
    }

    @Test
    void variasConferenciasNaoMudamNadaNoDia() {
        DiaDTO dia = diaDoExemplo();
        for (int i = 0; i < 3; i++) {
            conferir(corpo("diaId", dia.getId().toString(), "valorContado", "80", "trocoInicial", "20"));
        }
        assertEquals("EM_ANDAMENTO", estadoDoDia(dia.getId()));
        assertNull(encerradoEmDoDia(dia.getId()));
        assertEquals(Arrays.asList(null, null, null, null), valoresConferenciaDoDia(dia.getId()));
        assertEquals(1L, contarDias());
    }
}
