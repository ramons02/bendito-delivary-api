package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/**
 * Coerência do detalhe (HU-010) com as rotas vizinhas: lançamentos registrados
 * pelas rotas das HU-003, HU-004 e HU-005, um estorno pela HU-007 e encerramentos
 * pela HU-008 com sobra, falta e exato. O resumo e as movimentações são os mesmos
 * das rotas da HU-006 e da HU-007, os totais são os do histórico, e um detalhe
 * pedido durante o encerramento nunca mistura o antes e o depois.
 */
class DetalheDiaCoerenciaIT extends DiaIntegrationTestBase {

    private Map<String, Object> corpoDe(String caminho) {
        ResponseEntity<Map> resposta = restTemplate.getForEntity(url(caminho), Map.class);
        assertEquals(200, resposta.getStatusCode().value(), caminho);
        return resposta.getBody();
    }

    private Map<String, Object> detalheMapa(Long diaId) {
        return corpoDe("/api/v1/dias/" + diaId + "/detalhe");
    }

    /** Dia com vendas em dinheiro (com troco), digitais, despesa, sangria e uma venda estornada. */
    private Long diaComLancamentos(String dinheiro) {
        Long dia = criarDiaAtual().getId();
        assertEquals(201, registrarVenda(dia, dinheiro, "DINHEIRO", "200.00").getStatusCode().value());
        registrarVenda(dia, "30.00", "PIX");
        registrarVenda(dia, "12.34", "CARTAO_CREDITO");
        registrarSaida(dia, "20.00", "PAGAMENTO_MOTOBOY", "GAVETA");
        registrarSaida(dia, "7.50", "COMPRA_INSUMOS", "CONTA_PIX");
        registrarSaida(dia, "10.00", "SANGRIA", null);
        Long estornada = idDe(registrarVenda(dia, "500.00", "PIX"));
        assertEquals(200, estornar(dia, estornada).getStatusCode().value());
        return dia;
    }

    @Test
    @SuppressWarnings("unchecked")
    void detalheIgualAoResumoAListagemEOHistoricoComFechamentoCoerente() {
        Long sobra = diaComLancamentos("100.00");
        encerrarConferindo(sobra, "125.00", "50.00");
        Long falta = diaComLancamentos("80.00");
        encerrarConferindo(falta, "70.00", "25.00");
        Long exato = diaComLancamentos("60.00");
        encerrarConferindo(exato, "30.00", null);

        HistoricoDTO historico = restTemplate.getForEntity(url(ENCERRADOS), HistoricoDTO.class).getBody();
        assertNotNull(historico);

        Map<Long, String> situacoes = Map.of(sobra, "SOBRA", falta, "FALTA", exato, "EXATO");
        for (Long dia : List.of(sobra, falta, exato)) {
            Map<String, Object> detalhe = detalheMapa(dia);
            Map<String, Object> resumo = corpoDe("/api/v1/dias/" + dia + "/resumo");
            Map<String, Object> listagem = corpoDe("/api/v1/dias/" + dia + "/lancamentos");

            assertEquals(resumo, detalhe.get("resumo"));
            assertEquals(listagem.get("itens"), detalhe.get("movimentacoes"));
            List<Map<String, Object>> movimentacoes = (List<Map<String, Object>>) detalhe.get("movimentacoes");
            assertEquals(7, movimentacoes.size());
            assertEquals(1, movimentacoes.stream().filter(m -> Boolean.TRUE.equals(m.get("estornado"))).count());

            HistoricoItemDTO item = historico.itens().stream().filter(i -> i.id().equals(dia)).findFirst()
                    .orElseThrow();
            assertEquals(item.totalEntradas(), resumo.get("totalEntradas"));
            assertEquals(item.totalDespesas(), resumo.get("despesas"));
            assertEquals(item.totalSangrias(), resumo.get("sangrias"));
            assertEquals(item.resultado(), resumo.get("resultado"));

            Map<String, Object> fechamento = (Map<String, Object>) detalhe.get("fechamento");
            BigDecimal troco = new BigDecimal((String) fechamento.get("trocoInicial"));
            BigDecimal esperado = new BigDecimal((String) fechamento.get("valorEsperado"));
            BigDecimal contado = new BigDecimal((String) fechamento.get("valorContado"));
            BigDecimal diferenca = new BigDecimal((String) fechamento.get("diferenca"));
            BigDecimal gaveta = new BigDecimal((String) resumo.get("dinheiroEmGaveta"));
            assertEquals(0, gaveta.add(troco).compareTo(esperado), "esperado do dia " + dia);
            assertEquals(0, contado.subtract(esperado).compareTo(diferenca), "diferença do dia " + dia);
            assertEquals(situacoes.get(dia), fechamento.get("situacao"));
            assertEquals(item.diferenca(), fechamento.get("diferenca"));
            assertEquals(item.situacao(), fechamento.get("situacao"));
        }

        // Valores esperados à mão: gaveta = dinheiro - 20.00 - 10.00.
        assertEquals(new FechamentoDetalheDTO("50.00", "120.00", "125.00", "5.00", "SOBRA"),
                detalhe(sobra).getBody().fechamento());
        assertEquals(new FechamentoDetalheDTO("25.00", "75.00", "70.00", "-5.00", "FALTA"),
                detalhe(falta).getBody().fechamento());
        assertEquals(new FechamentoDetalheDTO("0.00", "30.00", "30.00", "0.00", "EXATO"),
                detalhe(exato).getBody().fechamento());
    }

    /**
     * Encerra pela conferência e confirmação, tolerando a recusa 422 da HU-008 com
     * novas tentativas.
     */
    private void encerrarComTentativas(Long diaId) {
        int status = 0;
        for (int tentativa = 0; tentativa < 20 && status != 200; tentativa++) {
            status = encerrar(diaId.toString()).getStatusCode().value();
        }
        assertEquals(200, status);
    }

    @Test
    void detalheDuranteOEncerramentoE422OuODiaEncerradoCompleto() throws Exception {
        final int rodadas = 3;
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            for (int rodada = 0; rodada < rodadas; rodada++) {
                Long dia = diaComLancamentos("40.00");
                ConcurrentLinkedQueue<ResponseEntity<Map>> leituras = new ConcurrentLinkedQueue<>();
                CountDownLatch antesDoFechamento = new CountDownLatch(3);
                CountDownLatch depoisDoFechamento = new CountDownLatch(3);
                AtomicBoolean fechado = new AtomicBoolean(false);
                AtomicBoolean lendo = new AtomicBoolean(true);
                Future<?> leitor = pool.submit(() -> {
                    while (lendo.get()) {
                        boolean jaFechado = fechado.get();
                        leituras.add(detalheComoMapa(dia));
                        antesDoFechamento.countDown();
                        if (jaFechado) {
                            depoisDoFechamento.countDown();
                        }
                    }
                    return null;
                });
                assertTrue(antesDoFechamento.await(30, TimeUnit.SECONDS));
                encerrarComTentativas(dia);
                fechado.set(true);
                assertTrue(depoisDoFechamento.await(30, TimeUnit.SECONDS));
                lendo.set(false);
                leitor.get(30, TimeUnit.SECONDS);

                Map<String, Object> finalDoDia = detalheMapa(dia);
                boolean viuRecusa = false;
                boolean viuEncerrado = false;
                for (ResponseEntity<Map> leitura : leituras) {
                    int status = leitura.getStatusCode().value();
                    if (status == 422) {
                        assertEquals("Este dia ainda não foi encerrado.", leitura.getBody().get("mensagem"));
                        viuRecusa = true;
                    } else {
                        assertEquals(200, status);
                        // O dia encerrado não muda: toda leitura completa é igual à final.
                        assertEquals(finalDoDia, leitura.getBody());
                        viuEncerrado = true;
                    }
                }
                assertTrue(viuRecusa, "deveria haver leituras do dia ainda em andamento");
                assertTrue(viuEncerrado, "deveria haver leituras do dia encerrado");
                assertNotNull(finalDoDia.get("fechamento"));
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
