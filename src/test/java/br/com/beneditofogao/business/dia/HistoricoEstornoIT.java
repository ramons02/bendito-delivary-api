package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Estorno no histórico filtrado (HU-009 com a HU-007): a venda estornada antes do
 * encerramento fica fora das entradas do item e dos totais do período, e continua
 * contada em {@code totalLancamentos}.
 */
class HistoricoEstornoIT extends DiaIntegrationTestBase {

    @Test
    void vendaEstornadaFicaForaDasEntradasEDentroDaContagem() {
        Long foraDoPeriodo = inserirDiaEncerrado("2020-01-10", "08:00", "2020-01-10T20:00:00-03:00", "0.00");
        lancarNoDia(foraDoPeriodo, "VENDA", "300.00", null);

        DiaDTO dia = criarDiaAtual();
        registrarVenda(dia.getId(), "100.00", "DINHEIRO");
        Long estornada = idDe(registrarVenda(dia.getId(), "40.00", "PIX"));
        registrarSaida(dia.getId(), "15.00", "COMPRA_INSUMOS", "GAVETA");
        Long saidaEstornada = idDe(registrarSaida(dia.getId(), "8.00", "SANGRIA", "GAVETA"));
        assertEquals(200, estornar(dia.getId(), estornada).getStatusCode().value());
        assertEquals(200, estornar(dia.getId(), saidaEstornada).getStatusCode().value());
        assertEquals(200, encerrar(dia.getId().toString()).getStatusCode().value());

        String data = dia.getDataInicio();
        HistoricoDTO historico = restTemplate.getForEntity(
                url(ENCERRADOS + "?dataInicial=" + data + "&dataFinal=" + data), HistoricoDTO.class).getBody();

        assertEquals(1, historico.itens().size());
        HistoricoItemDTO item = historico.itens().get(0);
        assertEquals(dia.getId(), item.id());
        assertEquals(4L, item.totalLancamentos());
        assertEquals("100.00", item.totalEntradas());
        assertEquals("15.00", item.totalDespesas());
        assertEquals("0.00", item.totalSangrias());
        assertEquals("85.00", item.resultado());

        TotaisPeriodoDTO totais = historico.totais();
        assertEquals(1, totais.quantidadeDias());
        assertEquals("100.00", totais.totalEntradas());
        assertEquals("15.00", totais.totalDespesas());
        assertEquals("0.00", totais.totalSangrias());
        assertEquals("85.00", totais.resultado());
    }
}
