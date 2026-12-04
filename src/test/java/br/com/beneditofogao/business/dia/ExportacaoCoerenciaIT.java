package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/**
 * Coerência da exportação em CSV (HU-011) com as leituras das outras histórias:
 * cada valor do arquivo é o mesmo que o histórico (HU-002 e HU-009), o resumo
 * (HU-006), o fechamento gravado (HU-008) e o detalhe (HU-010) mostram.
 */
class ExportacaoCoerenciaIT extends ExportacaoIntegrationTestBase {

    /** Massa variada: exemplo do contrato, dia sem conferência, estornos e um dia encerrado pela API. */
    private void massa() {
        diaDez();
        diaDoCenario7();
        Long d9 = diaEncerrado("2026-03-09", "08:00", "2026-03-09T20:30:00-03:00", null, null, null, null);
        venda(d9, "2026-03-09T10:00:00-03:00", "100.00", "TELEFONE", "PIX", null, null);
        Long estornada = saida(d9, "2026-03-09T11:00:00-03:00", "70.00", "OUTRAS_DESPESAS", "CONTA_PIX", null);
        estornadoEm(estornada, "2026-03-09T11:05:00-03:00");

        // Dia de hoje, lançado e encerrado pelas rotas, com sangria e um estorno.
        DiaDTO hoje = criarDiaAtual();
        registrarVenda(hoje.getId(), "123.45", "DINHEIRO");
        registrarVenda(hoje.getId(), "10.10", "CARTAO_DEBITO");
        registrarSaida(hoje.getId(), "20.00", "SANGRIA", "GAVETA");
        registrarSaida(hoje.getId(), "3.33", "COMPRA_EMERGENCIAL", "CONTA_PIX");
        Long estornar = idDe(registrarVenda(hoje.getId(), "99.99", "PIX"));
        assertEquals(200, estornar(hoje.getId(), estornar).getStatusCode().value());
        encerrarConferindo(hoje.getId(), "100.00", "5.00");
    }

    private static String decimal(String celula) {
        return celula.isEmpty() ? null : celula.replace(',', '.');
    }

    private static String dataIso(String dataCsv) {
        String[] p = dataCsv.split("/");
        return p[2] + "-" + p[1] + "-" + p[0];
    }

    private ResponseEntity<Map> historico(String consulta) {
        return restTemplate.getForEntity(URI.create(url(ENCERRADOS) + consulta), Map.class);
    }

    @SuppressWarnings("unchecked")
    private void confereLista(String consulta) {
        List<String> linhas = linhas(exportarLista(consulta));
        Map<String, Object> historico = historico(consulta).getBody();
        List<Map<String, Object>> itens = (List<Map<String, Object>>) historico.get("itens");
        List<String[]> dias = linhas.subList(1, linhas.size() - 1).stream()
                .map(linha -> linha.split(";", -1))
                .toList();

        assertEquals(itens.size(), dias.size());
        for (int i = 0; i < dias.size(); i++) {
            String[] csv = dias.get(i);
            Map<String, Object> item = itens.get(i);
            Long diaId = ((Number) item.get("id")).longValue();
            // Mesma ordem e mesmos valores da lista do histórico (HU-002 e HU-009).
            assertEquals(item.get("dataInicio"), dataIso(csv[0]));
            assertEquals(item.get("totalEntradas"), decimal(csv[4]));
            assertEquals(item.get("totalDespesas"), decimal(csv[5]));
            assertEquals(item.get("totalSangrias"), decimal(csv[6]));
            assertEquals(item.get("resultado"), decimal(csv[7]));
            assertEquals(item.get("diferenca"), decimal(csv[10]));

            // Mesmos valores do resumo da HU-006.
            ResumoDiaDTO resumo = resumo(diaId).getBody();
            assertEquals(resumo.totalEntradas(), decimal(csv[4]));
            assertEquals(resumo.despesas(), decimal(csv[5]));
            assertEquals(resumo.sangrias(), decimal(csv[6]));
            assertEquals(resumo.resultado(), decimal(csv[7]));

            // Fechamento igual às colunas gravadas pela HU-008 e ao detalhe da HU-010.
            List<String> gravados = valoresConferenciaDoDia(diaId);
            List<String> doCsv = Arrays.asList(decimal(csv[3]), decimal(csv[8]), decimal(csv[9]),
                    decimal(csv[10]));
            assertEquals(gravados, doCsv);
            Map<String, Object> fechamento = (Map<String, Object>) detalheComoMapa(diaId).getBody().get("fechamento");
            assertEquals(Arrays.asList(fechamento.get("trocoInicial"), fechamento.get("valorEsperado"),
                    fechamento.get("valorContado"), fechamento.get("diferenca")), doCsv);
        }

        // Total igual aos totais do período da HU-009 para o mesmo filtro.
        Map<String, Object> totais = (Map<String, Object>) historico.get("totais");
        String[] total = linhas.get(linhas.size() - 1).split(";", -1);
        int quantidade = ((Number) totais.get("quantidadeDias")).intValue();
        assertEquals(CsvFormatador.linhaDeTotal(quantidade), total[0]);
        assertEquals(totais.get("totalEntradas"), decimal(total[4]));
        assertEquals(totais.get("totalDespesas"), decimal(total[5]));
        assertEquals(totais.get("totalSangrias"), decimal(total[6]));
        assertEquals(totais.get("resultado"), decimal(total[7]));
    }

    @Test
    void listaIgualAoHistoricoAoResumoEAoDetalheEmTodoOHistorico() {
        massa();
        confereLista("");
    }

    @Test
    void listaIgualAoHistoricoNosFiltros() {
        massa();
        confereLista("?dataInicial=2026-03-10&dataFinal=2026-03-11");
        confereLista("?dataFinal=2026-03-10");
        confereLista("?dataInicial=2026-03-11");
        confereLista("?dataInicial=2026-03-11&dataFinal=2026-03-09");
    }
}
