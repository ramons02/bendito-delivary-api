package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/**
 * Coerência do histórico (HU-009) com as rotas das HU-003, HU-005, HU-006 e HU-008:
 * lançamentos e encerramentos pela API real, valores de cada item iguais aos do
 * resumo do dia, diferença igual a contado menos esperado e totais iguais à soma
 * dos itens.
 */
class HistoricoCoerenciaIT extends DiaIntegrationTestBase {

    private ResponseEntity<HistoricoDTO> listar(String consulta) {
        return restTemplate.getForEntity(url(ENCERRADOS + consulta), HistoricoDTO.class);
    }

    /** Confere o caixa com o contado informado e encerra com o esperado devolvido. */
    private String encerrarContando(Long diaId, String contado) {
        String id = diaId.toString();
        ResponseEntity<Map> conferencia = conferir(corpo("diaId", id, "valorContado", contado));
        assertEquals(200, conferencia.getStatusCode().value());
        String esperado = (String) conferencia.getBody().get("valorEsperado");
        ResponseEntity<Map> encerramento = encerrarCom(
                corpo("diaId", id, "valorContado", contado, "valorEsperado", esperado));
        assertEquals(200, encerramento.getStatusCode().value());
        return esperado;
    }

    @Test
    void itensIguaisAoResumoDiferencaContadoMenosEsperadoETotaisSomados() {
        // Dia com sobra: esperado 45.00 (100.00 em dinheiro menos 45.00 e 10.00 da gaveta).
        Long sobra = diaDoExemplo().getId();
        registrarSaida(sobra, "10.00", "SANGRIA", "GAVETA");
        String esperadoSobra = encerrarContando(sobra, "50.00");

        // Dia com falta.
        Long falta = criarDiaAtual().getId();
        registrarVenda(falta, "80.00", "DINHEIRO");
        registrarVenda(falta, "12.34", "PIX");
        registrarSaida(falta, "100.00", "COMPRA_INSUMOS", "CONTA_PIX");
        String esperadoFalta = encerrarContando(falta, "77.00");

        // Dia exato, encerrado por último.
        Long exato = criarDiaAtual().getId();
        registrarVenda(exato, "19.90", "DINHEIRO");
        Long estornada = idDe(registrarVenda(exato, "500.00", "PIX"));
        assertEquals(200, estornar(exato, estornada).getStatusCode().value());
        String esperadoExato = encerrarContando(exato, "19.90");

        Long emAndamento = criarDiaAtual().getId();
        registrarVenda(emAndamento, "999.00", "PIX");

        HistoricoDTO historico = listar("").getBody();

        List<HistoricoItemDTO> itens = historico.itens();
        assertEquals(List.of(exato, falta, sobra), itens.stream().map(HistoricoItemDTO::id).toList());

        for (HistoricoItemDTO item : itens) {
            ResumoDiaDTO resumo = resumo(item.id()).getBody();
            assertEquals(resumo.totalEntradas(), item.totalEntradas());
            assertEquals(resumo.despesas(), item.totalDespesas());
            assertEquals(resumo.sangrias(), item.totalSangrias());
            assertEquals(resumo.resultado(), item.resultado());
        }

        assertEquals(diferenca("50.00", esperadoSobra), itens.get(2).diferenca());
        assertEquals("5.00", itens.get(2).diferenca());
        assertEquals("SOBRA", itens.get(2).situacao());
        assertEquals(diferenca("77.00", esperadoFalta), itens.get(1).diferenca());
        assertEquals("-3.00", itens.get(1).diferenca());
        assertEquals("FALTA", itens.get(1).situacao());
        assertEquals(diferenca("19.90", esperadoExato), itens.get(0).diferenca());
        assertEquals("0.00", itens.get(0).diferenca());
        assertEquals("EXATO", itens.get(0).situacao());

        assertTotaisSaoASomaDosItens(historico);
        assertEquals("19.90", itens.get(0).totalEntradas());
    }

    @Test
    void sobraNoDiaRecemEncerradoApareceNoTopo() {
        Long antigo = criarDiaAtual().getId();
        registrarVenda(antigo, "10.00", "DINHEIRO");
        encerrarContando(antigo, "10.00");
        Long recente = criarDiaAtual().getId();
        registrarVenda(recente, "20.00", "DINHEIRO");
        String esperado = encerrarContando(recente, "25.00");

        HistoricoDTO historico = listar("").getBody();

        HistoricoItemDTO topo = historico.itens().get(0);
        assertEquals(recente, topo.id());
        assertEquals(diferenca("25.00", esperado), topo.diferenca());
        assertEquals("5.00", topo.diferenca());
        assertEquals("SOBRA", topo.situacao());
        assertEquals(2, historico.totais().quantidadeDias());
        assertTotaisSaoASomaDosItens(historico);
    }

    @Test
    void quatrocentosDiasNoTetoSomamSemPerda() {
        jdbc.update("""
                INSERT INTO dia (data_inicio, hora_inicio, estado, encerrado_em, data_hora_criacao, ativo,
                                 troco_inicial, valor_esperado, valor_contado, diferenca)
                SELECT DATE '2025-01-01' + g, TIME '08:00', 'ENCERRADO',
                       TIMESTAMPTZ '2025-01-01 22:00:00-03' + g * INTERVAL '1 day', now(), true,
                       0, 99999.99, 99999.99, 0
                FROM generate_series(0, 399) AS g
                """);
        jdbc.update("""
                INSERT INTO lancamento (dia_id, tipo, valor, canal, forma_pagamento, origem,
                                        registrado_em, data_hora_criacao, valor_recebido, troco, ativo)
                SELECT id, 'VENDA', 99999.99, 'WHATSAPP_BALCAO', 'DINHEIRO', 'MANUAL', now(), now(),
                       99999.99, 0, true
                FROM dia
                """);

        HistoricoDTO historico = listar("").getBody();

        assertEquals(400, historico.itens().size());
        assertEquals(400, historico.totais().quantidadeDias());
        assertEquals("39999996.00", historico.totais().totalEntradas());
        assertEquals("0.00", historico.totais().totalDespesas());
        assertEquals("39999996.00", historico.totais().resultado());
        historico.itens().forEach(item -> assertEquals("99999.99", item.totalEntradas()));
        assertTotaisSaoASomaDosItens(historico);
    }

    private static String diferenca(String contado, String esperado) {
        return new BigDecimal(contado).subtract(new BigDecimal(esperado)).setScale(2).toPlainString();
    }

    private static void assertTotaisSaoASomaDosItens(HistoricoDTO historico) {
        BigDecimal entradas = BigDecimal.ZERO;
        BigDecimal despesas = BigDecimal.ZERO;
        BigDecimal sangrias = BigDecimal.ZERO;
        BigDecimal resultado = BigDecimal.ZERO;
        for (HistoricoItemDTO item : historico.itens()) {
            entradas = entradas.add(new BigDecimal(item.totalEntradas()));
            despesas = despesas.add(new BigDecimal(item.totalDespesas()));
            sangrias = sangrias.add(new BigDecimal(item.totalSangrias()));
            resultado = resultado.add(new BigDecimal(item.resultado()));
        }
        TotaisPeriodoDTO totais = historico.totais();
        assertEquals(historico.itens().size(), totais.quantidadeDias());
        assertEquals(entradas.setScale(2).toPlainString(), totais.totalEntradas());
        assertEquals(despesas.setScale(2).toPlainString(), totais.totalDespesas());
        assertEquals(sangrias.setScale(2).toPlainString(), totais.totalSangrias());
        assertEquals(resultado.setScale(2).toPlainString(), totais.resultado());
    }
}
