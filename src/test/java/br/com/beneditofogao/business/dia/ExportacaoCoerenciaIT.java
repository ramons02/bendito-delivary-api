package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.com.beneditofogao.business.lancamento.CanalVenda;
import br.com.beneditofogao.business.lancamento.CategoriaSaida;
import br.com.beneditofogao.business.lancamento.FormaPagamento;
import br.com.beneditofogao.business.lancamento.OrigemRecurso;
import java.net.URI;
import java.time.OffsetDateTime;
import java.time.ZoneId;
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

    // Detalhe de um dia.

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    /** Valor de uma linha "nome;valor" do bloco do resumo. */
    private static String campo(List<String> linhas, String nome) {
        return linhas.stream()
                .filter(linha -> linha.startsWith(nome + ";"))
                .findFirst()
                .map(linha -> linha.substring(nome.length() + 1))
                .orElseThrow();
    }

    private static String nomeMostrado(Map<String, Object> m) {
        if ("VENDA".equals(m.get("tipo"))) {
            return CanalVenda.valueOf((String) m.get("canal")).getNome() + ";"
                    + FormaPagamento.valueOf((String) m.get("formaPagamento")).getNome();
        }
        return CategoriaSaida.valueOf((String) m.get("categoria")).getNome() + ";"
                + OrigemRecurso.valueOf((String) m.get("origemRecurso")).getNome();
    }

    @SuppressWarnings("unchecked")
    private void confereDetalhe(Long diaId) {
        List<String> linhas = linhas(exportarDetalhe(diaId));
        Map<String, Object> detalhe = detalheComoMapa(diaId).getBody();
        Map<String, Object> resumoDoDetalhe = (Map<String, Object>) detalhe.get("resumo");
        Map<String, Object> fechamento = (Map<String, Object>) detalhe.get("fechamento");
        ResumoDiaDTO resumo = resumo(diaId).getBody();

        // Resumo do CSV igual ao do detalhe da HU-010 e ao resumo da HU-006.
        assertEquals(resumoDoDetalhe.get("totalEntradas"), decimal(campo(linhas, "Entradas")));
        assertEquals(resumoDoDetalhe.get("despesas"), decimal(campo(linhas, "Despesas")));
        assertEquals(resumoDoDetalhe.get("sangrias"), decimal(campo(linhas, "Sangrias")));
        assertEquals(resumoDoDetalhe.get("resultado"), decimal(campo(linhas, "Resultado do dia")));
        assertEquals(resumo.totalEntradas(), decimal(campo(linhas, "Entradas")));
        assertEquals(resumo.despesas(), decimal(campo(linhas, "Despesas")));
        assertEquals(resumo.sangrias(), decimal(campo(linhas, "Sangrias")));
        assertEquals(resumo.resultado(), decimal(campo(linhas, "Resultado do dia")));
        assertEquals(fechamento.get("trocoInicial"), decimal(campo(linhas, "Troco que estava na gaveta")));
        assertEquals(fechamento.get("valorEsperado"), decimal(campo(linhas, "Esperado em gaveta")));
        assertEquals(fechamento.get("valorContado"), decimal(campo(linhas, "Contado em gaveta")));
        assertEquals(fechamento.get("diferenca"), decimal(campo(linhas, "Diferença")));
        assertEquals(dataIso(campo(linhas, "Data")), detalhe.get("dataInicio"));
        assertEquals(((String) detalhe.get("horaInicio")).substring(0, 5), campo(linhas, "Início"));
        assertEquals(CsvFormatador.hora(OffsetDateTime.parse((String) detalhe.get("encerradoEm")), FUSO),
                campo(linhas, "Fechamento"));

        // Movimentações iguais às da listagem da HU-007, na mesma ordem.
        List<Map<String, Object>> listagem = (List<Map<String, Object>>) restTemplate
                .getForEntity(URI.create(url("/api/v1/dias/" + diaId + "/lancamentos")), Map.class)
                .getBody().get("itens");
        int cabecalho = linhas.indexOf(
                "Horário;Tipo;Descrição;Canal ou categoria;Pagamento ou origem;Valor;Situação;Estornada em");
        List<String> movimentacoes = linhas.subList(cabecalho + 1, linhas.size());
        assertEquals(listagem.size(), movimentacoes.size());
        for (int i = 0; i < listagem.size(); i++) {
            Map<String, Object> m = listagem.get(i);
            String estornadoEm = (String) m.get("estornadoEm");
            String esperado = String.join(";",
                    CsvFormatador.hora(OffsetDateTime.parse((String) m.get("registradoEm")), FUSO),
                    "VENDA".equals(m.get("tipo")) ? "Venda" : "Saída",
                    CsvFormatador.textoLivre((String) m.get("descricao")),
                    nomeMostrado(m),
                    ((String) m.get("valor")).replace('.', ','),
                    Boolean.TRUE.equals(m.get("estornado")) ? "Estornada" : "Válida",
                    estornadoEm == null ? "" : CsvFormatador.dataHoraEstorno(OffsetDateTime.parse(estornadoEm), FUSO));
            assertEquals(esperado, movimentacoes.get(i));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void detalheIgualAoDetalheAoResumoEAListagemEmCadaDia() {
        massa();

        List<Map<String, Object>> itens = (List<Map<String, Object>>) historico("").getBody().get("itens");
        assertEquals(4, itens.size());
        for (Map<String, Object> item : itens) {
            confereDetalhe(((Number) item.get("id")).longValue());
        }
    }
}
