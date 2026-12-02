package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Contrato de `GET /api/v1/dias/{diaId}/resumo`: campos, formato dos valores, as
 * cinco formas em ordem, os indicadores e o 404 de dia não encontrado.
 */
class ResumoDiaControllerIT extends DiaIntegrationTestBase {

    private static final List<String> CAMPOS = List.of("diaId", "estado", "dataInicio", "horaInicio",
            "vendasEmDinheiro", "saidasDaGaveta", "dinheiroEmGaveta", "recebimentosDigitais",
            "porFormaPagamento", "totalEntradas", "despesas", "sangrias", "resultado",
            "dinheiroEmGavetaNegativo", "resultadoNegativo");

    private static final List<String> ORDEM_DAS_FORMAS =
            List.of("PIX", "CARTAO_CREDITO", "CARTAO_DEBITO", "VOUCHER_VR", "PAGO_ONLINE_APP");

    @Test
    void respondeTodosOsCamposDoContrato() {
        DiaDTO dia = criarDiaAtual();
        registrarVenda(dia.getId(), "100.00", "DINHEIRO");
        registrarVenda(dia.getId(), "50.00", "PIX");
        registrarSaida(dia.getId(), "15.00", "SANGRIA", "GAVETA");

        ResponseEntity<Map> resposta = restTemplate.getForEntity(
                url("/api/v1/dias/" + dia.getId() + "/resumo"), Map.class);

        assertEquals(HttpStatus.OK, resposta.getStatusCode());
        Map<String, Object> corpo = resposta.getBody();
        assertNotNull(corpo);
        assertEquals(CAMPOS.size(), corpo.size(), corpo.keySet().toString());
        assertTrue(corpo.keySet().containsAll(CAMPOS), corpo.keySet().toString());
        assertInstanceOf(Number.class, corpo.get("diaId"));
        assertEquals(dia.getId().longValue(), ((Number) corpo.get("diaId")).longValue());
        assertEquals("EM_ANDAMENTO", corpo.get("estado"));
        assertEquals(dia.getDataInicio(), corpo.get("dataInicio"));
        assertEquals(dia.getHoraInicio(), corpo.get("horaInicio"));
        assertEquals("100.00", corpo.get("vendasEmDinheiro"));
        assertEquals("15.00", corpo.get("saidasDaGaveta"));
        assertEquals("85.00", corpo.get("dinheiroEmGaveta"));
        assertEquals("50.00", corpo.get("recebimentosDigitais"));
        assertEquals("150.00", corpo.get("totalEntradas"));
        assertEquals("0.00", corpo.get("despesas"));
        assertEquals("15.00", corpo.get("sangrias"));
        assertEquals("150.00", corpo.get("resultado"));
        assertEquals(false, corpo.get("dinheiroEmGavetaNegativo"));
        assertEquals(false, corpo.get("resultadoNegativo"));
        List<Map<String, Object>> formas = (List<Map<String, Object>>) corpo.get("porFormaPagamento");
        assertEquals(ORDEM_DAS_FORMAS, formas.stream().map(item -> item.get("formaPagamento")).toList());
        assertEquals(List.of("50.00", "0.00", "0.00", "0.00", "0.00"),
                formas.stream().map(item -> item.get("total")).toList());
    }

    @Test
    void diaSemLancamentosVemZerado() {
        DiaDTO dia = criarDiaAtual();

        ResumoDiaDTO resumo = resumo(dia.getId()).getBody();

        assertNotNull(resumo);
        for (String valor : List.of(resumo.vendasEmDinheiro(), resumo.saidasDaGaveta(),
                resumo.dinheiroEmGaveta(), resumo.recebimentosDigitais(), resumo.totalEntradas(),
                resumo.despesas(), resumo.sangrias(), resumo.resultado())) {
            assertEquals("0.00", valor);
        }
        assertEquals(ORDEM_DAS_FORMAS,
                resumo.porFormaPagamento().stream().map(FormaPagamentoTotalDTO::formaPagamento).toList());
        resumo.porFormaPagamento().forEach(item -> assertEquals("0.00", item.total()));
        assertFalse(resumo.dinheiroEmGavetaNegativo());
        assertFalse(resumo.resultadoNegativo());
    }

    @Test
    void indicadoresDeSaldoNegativo() {
        DiaDTO dia = criarDiaAtual();
        registrarVenda(dia.getId(), "10.00", "DINHEIRO");
        registrarSaida(dia.getId(), "50.00", "COMPRA_EMERGENCIAL", "GAVETA");

        ResumoDiaDTO resumo = resumo(dia.getId()).getBody();

        assertNotNull(resumo);
        assertEquals("-40.00", resumo.dinheiroEmGaveta());
        assertEquals("-40.00", resumo.resultado());
        assertTrue(resumo.dinheiroEmGavetaNegativo());
        assertTrue(resumo.resultadoNegativo());
    }

    @Test
    void diaEncerradoTambemTemResumo() {
        DiaDTO dia = criarDiaAtual();
        registrarVenda(dia.getId(), "42.00", "CARTAO_DEBITO");
        encerrar(dia.getId().toString());

        ResponseEntity<ResumoDiaDTO> resposta = resumo(dia.getId());

        assertEquals(HttpStatus.OK, resposta.getStatusCode());
        assertEquals("ENCERRADO", resposta.getBody().estado());
        assertEquals("42.00", resposta.getBody().totalEntradas());
        assertEquals("42.00", resposta.getBody().porFormaPagamento().get(2).total());
    }

    @Test
    void zerosAEsquerdaRespondemOMesmoDia() {
        DiaDTO dia = criarDiaAtual();
        registrarVenda(dia.getId(), "9.90", "PIX");

        ResponseEntity<ResumoDiaDTO> resposta = resumo("0" + dia.getId());

        assertEquals(HttpStatus.OK, resposta.getStatusCode());
        assertEquals(dia.getId(), resposta.getBody().diaId());
        assertEquals("9.90", resposta.getBody().totalEntradas());
    }

    @Test
    void diaInexistenteRespondeNaoEncontrado() {
        DiaDTO dia = criarDiaAtual();

        ResponseEntity<Map> resposta = resumoComErro(String.valueOf(dia.getId() + 1000));

        assertEquals(HttpStatus.NOT_FOUND, resposta.getStatusCode());
        assertEquals("Dia não encontrado.", resposta.getBody().get("mensagem"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "atual", "+17", "-1", "99999999999999999999"})
    void formatoInvalidoRespondeNaoEncontrado(String diaId) {
        criarDiaAtual();
        long dias = contarDias();

        ResponseEntity<Map> resposta = resumoComErro(diaId);

        assertEquals(HttpStatus.NOT_FOUND, resposta.getStatusCode(), diaId);
        assertEquals("Dia não encontrado.", resposta.getBody().get("mensagem"));
        assertEquals(dias, contarDias());
    }
}
