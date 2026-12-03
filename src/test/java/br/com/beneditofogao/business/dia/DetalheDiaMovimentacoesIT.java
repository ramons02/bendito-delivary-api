package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/**
 * Movimentações do detalhe do dia encerrado (HU-010, T021): todas, inclusive as
 * estornadas, da mais recente para a mais antiga e por {@code id} decrescente no mesmo
 * instante, com o recebido e o troco da venda em dinheiro, a estornada fora do resumo
 * e o dia sem movimentações com a lista vazia e os totais zerados.
 */
class DetalheDiaMovimentacoesIT extends DiaIntegrationTestBase {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> movimentacoes(Map<String, Object> corpo) {
        return (List<Map<String, Object>>) corpo.get("movimentacoes");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> resumoDe(Map<String, Object> corpo) {
        return (Map<String, Object>) corpo.get("resumo");
    }

    @Test
    void todasAsMovimentacoesNaOrdemComEstornoRecebidoETroco() {
        DiaDTO dia = criarDiaAtual();
        Long diaId = dia.getId();
        Long dinheiro = idDe(registrarVenda(diaId, "50.00", "DINHEIRO", "70.00"));
        Long saida = idDe(registrarSaida(diaId, "10.00", "PAGAMENTO_MOTOBOY", "GAVETA"));
        Long pix = idDe(registrarVenda(diaId, "30.00", "PIX"));
        assertEquals(200, estornar(diaId, pix).getStatusCode().value());

        // A venda em dinheiro e a saída no mesmo instante, uma hora antes do PIX: o
        // desempate é pelo id decrescente.
        jdbc.update("UPDATE lancamento SET registrado_em = (SELECT registrado_em FROM lancamento WHERE id = ?)"
                + " - interval '1 hour' WHERE id IN (?, ?)", pix, dinheiro, saida);
        encerrarConferindo(diaId, "40.00", null);
        // Estorno registrado depois da meia-noite, com data posterior à de início do dia.
        jdbc.update("""
                UPDATE lancamento
                   SET estornado_em = ((SELECT data_inicio FROM dia WHERE id = ?) + 1 + time '00:30')
                                      AT TIME ZONE 'America/Sao_Paulo'
                 WHERE id = ?
                """, diaId, pix);

        ResponseEntity<Map> resposta = detalheComoMapa(diaId);
        assertEquals(200, resposta.getStatusCode().value());
        List<Map<String, Object>> lista = movimentacoes(resposta.getBody());

        assertEquals(List.of(pix, saida, dinheiro),
                lista.stream().map(m -> ((Number) m.get("id")).longValue()).toList());

        Map<String, Object> estornada = lista.get(0);
        assertEquals(true, estornada.get("estornado"));
        OffsetDateTime estornadoEm = OffsetDateTime.parse((String) estornada.get("estornadoEm"));
        LocalDate inicio = LocalDate.parse(dia.getDataInicio());
        assertEquals(inicio.plusDays(1), estornadoEm.atZoneSameInstant(FUSO).toLocalDate());

        Map<String, Object> saidaLida = lista.get(1);
        assertEquals(false, saidaLida.get("estornado"));
        assertNull(saidaLida.get("estornadoEm"));
        assertEquals("PAGAMENTO_MOTOBOY", saidaLida.get("categoria"));
        assertNull(saidaLida.get("valorRecebido"));

        Map<String, Object> vendaDinheiro = lista.get(2);
        assertEquals("50.00", vendaDinheiro.get("valor"));
        assertEquals("70.00", vendaDinheiro.get("valorRecebido"));
        assertEquals("20.00", vendaDinheiro.get("troco"));
        assertEquals(false, vendaDinheiro.get("estornado"));

        Map<String, Object> resumo = resumoDe(resposta.getBody());
        assertEquals("50.00", resumo.get("totalEntradas"));
        assertEquals("10.00", resumo.get("despesas"));
        assertEquals("40.00", resumo.get("resultado"));
    }

    @Test
    void diaEncerradoSemMovimentacoesTemListaVaziaETotaisZerados() {
        Long diaId = inserirDiaEncerrado("2026-11-20", "08:00", "2026-11-20T22:00:00-03:00", null);

        ResponseEntity<Map> resposta = detalheComoMapa(diaId);

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(List.of(), movimentacoes(resposta.getBody()));
        Map<String, Object> resumo = resumoDe(resposta.getBody());
        assertNotNull(resumo);
        for (String campo : List.of("totalEntradas", "despesas", "sangrias", "resultado")) {
            assertEquals("0.00", resumo.get(campo), campo);
        }
    }
}
