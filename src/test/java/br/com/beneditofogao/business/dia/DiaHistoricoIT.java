package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class DiaHistoricoIT extends DiaIntegrationTestBase {

    @Test
    void historicoComecaVazio() {
        var resposta = historico();

        assertEquals(HttpStatus.OK, resposta.getStatusCode());
        assertNotNull(resposta.getBody());
        assertTrue(resposta.getBody().itens().isEmpty());
    }

    @Test
    void listaOsDiasEncerradosDoMaisRecenteParaOMaisAntigo() {
        DiaDTO diaA = criarDiaAtual();
        lancar(diaA.getId(), "VENDA", "100.50");
        lancar(diaA.getId(), "SAIDA", "20.25");
        DiaDTO diaB = encerrar(diaA.getId().toString()).getBody().diaEmAndamento();

        lancar(diaB.getId(), "VENDA", "50.00");
        lancar(diaB.getId(), "SAIDA", "10.00");
        DiaDTO diaC = encerrar(diaB.getId().toString()).getBody().diaEmAndamento();

        Long semMovimentacoes = jdbc.queryForObject("""
                INSERT INTO dia (data_inicio, hora_inicio, estado, encerrado_em, data_hora_criacao, ativo)
                VALUES (CURRENT_DATE - 1, TIME '08:00', 'ENCERRADO',
                        now() - INTERVAL '1 day', now(), true)
                RETURNING id
                """, Long.class);

        List<DiaDTO> itens = historico().getBody().itens();

        assertEquals(3, itens.size());
        assertEquals(diaB.getId(), itens.get(0).getId());
        assertEquals(diaA.getId(), itens.get(1).getId());
        assertEquals(semMovimentacoes, itens.get(2).getId());

        DiaDTO maisRecente = itens.get(0);
        assertEquals("ENCERRADO", maisRecente.getEstado());
        assertNotNull(maisRecente.getEncerradoEm());
        assertEquals(2L, maisRecente.getTotalLancamentos());
        assertEquals("50.00", maisRecente.getTotalEntradas());
        assertEquals("10.00", maisRecente.getTotalDespesas());
        assertEquals("0.00", maisRecente.getTotalSangrias());
        assertEquals("40.00", maisRecente.getResultado());

        DiaDTO anterior = itens.get(1);
        assertEquals(2L, anterior.getTotalLancamentos());
        assertEquals("100.50", anterior.getTotalEntradas());
        assertEquals("20.25", anterior.getTotalDespesas());
        assertEquals("0.00", anterior.getTotalSangrias());
        assertEquals("80.25", anterior.getResultado());

        DiaDTO vazio = itens.get(2);
        assertEquals(0L, vazio.getTotalLancamentos());
        assertEquals("0.00", vazio.getTotalEntradas());
        assertEquals("0.00", vazio.getTotalDespesas());
        assertEquals("0.00", vazio.getTotalSangrias());
        assertEquals("0.00", vazio.getResultado());

        OffsetDateTime primeiro = OffsetDateTime.parse(itens.get(0).getEncerradoEm());
        OffsetDateTime segundo = OffsetDateTime.parse(itens.get(1).getEncerradoEm());
        OffsetDateTime terceiro = OffsetDateTime.parse(itens.get(2).getEncerradoEm());
        assertTrue(primeiro.isAfter(segundo) || primeiro.isEqual(segundo));
        assertTrue(segundo.isAfter(terceiro));

        assertEquals(diaC.getId(), criarDiaAtual().getId());
        assertEquals(4L, contarDias());
        assertEquals(1L, contarDiasEmAndamento());
    }

    @Test
    void osTotaisDoHistoricoNaoSomamOsEstornadosMasContamTodos() {
        DiaDTO dia = criarDiaAtual();
        registrarVenda(dia.getId(), "100.00", "DINHEIRO");
        Long vendaEstornada = idDe(registrarVenda(dia.getId(), "30.00", "PIX"));
        registrarSaida(dia.getId(), "20.00", "PAGAMENTO_MOTOBOY", "GAVETA");
        Long saidaEstornada = idDe(registrarSaida(dia.getId(), "5.00", "COMPRA_INSUMOS", "CONTA_PIX"));
        registrarSaida(dia.getId(), "10.00", "SANGRIA", null);
        Long sangriaEstornada = idDe(registrarSaida(dia.getId(), "7.00", "SANGRIA", null));
        assertEquals(200, estornar(dia.getId(), vendaEstornada).getStatusCode().value());
        assertEquals(200, estornar(dia.getId(), saidaEstornada).getStatusCode().value());
        assertEquals(200, estornar(dia.getId(), sangriaEstornada).getStatusCode().value());
        encerrar(dia.getId().toString());

        DiaDTO encerrado = historico().getBody().itens().get(0);

        assertEquals(6L, encerrado.getTotalLancamentos());
        assertEquals("100.00", encerrado.getTotalEntradas());
        assertEquals("20.00", encerrado.getTotalDespesas());
        assertEquals("10.00", encerrado.getTotalSangrias());
        assertEquals("80.00", encerrado.getResultado());
    }

    @Test
    void osValoresDoHistoricoNaoMudamEmConsultasPosteriores() {
        DiaDTO dia = criarDiaAtual();
        lancar(dia.getId(), "VENDA", "200.00");
        lancar(dia.getId(), "SAIDA", "35.50");
        encerrar(dia.getId().toString());

        DiaDTO primeiraLeitura = historico().getBody().itens().get(0);
        DiaDTO segundaLeitura = historico().getBody().itens().get(0);

        assertEquals(primeiraLeitura.getId(), segundaLeitura.getId());
        assertEquals(primeiraLeitura.getTotalLancamentos(), segundaLeitura.getTotalLancamentos());
        assertEquals(primeiraLeitura.getTotalEntradas(), segundaLeitura.getTotalEntradas());
        assertEquals(primeiraLeitura.getTotalDespesas(), segundaLeitura.getTotalDespesas());
        assertEquals(primeiraLeitura.getTotalSangrias(), segundaLeitura.getTotalSangrias());
        assertEquals(primeiraLeitura.getResultado(), segundaLeitura.getResultado());
        assertEquals("164.50", segundaLeitura.getResultado());
    }
}
