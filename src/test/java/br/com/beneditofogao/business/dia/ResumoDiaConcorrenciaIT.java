package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

/**
 * Regressão de concorrência: com vendas e saídas sendo gravadas e o dia sendo
 * fechado no meio, cada resumo lido é coerente consigo mesmo, porque todos os
 * valores vêm do mesmo instante.
 */
class ResumoDiaConcorrenciaIT extends DiaIntegrationTestBase {

    private static BigDecimal v(String valor) {
        return new BigDecimal(valor);
    }

    private static void conferirRelacoes(ResumoDiaDTO r) {
        BigDecimal somaFormas = r.porFormaPagamento().stream()
                .map(item -> v(item.total())).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(v(r.recebimentosDigitais()), somaFormas);
        assertEquals(v(r.totalEntradas()), v(r.vendasEmDinheiro()).add(somaFormas));
        assertTrue(v(r.saidasDaGaveta()).compareTo(v(r.sangrias())) >= 0,
                "saídas da gaveta menores que as sangrias: " + r);
        assertEquals(v(r.dinheiroEmGaveta()), v(r.vendasEmDinheiro()).subtract(v(r.saidasDaGaveta())));
        assertEquals(v(r.resultado()), v(r.totalEntradas()).subtract(v(r.despesas())));
        assertEquals(v(r.dinheiroEmGaveta()).signum() < 0, r.dinheiroEmGavetaNegativo());
        assertEquals(v(r.resultado()).signum() < 0, r.resultadoNegativo());
    }

    @Test
    void leiturasDuranteGravacoesEFechamentoSaoCoerentes() throws Exception {
        Long dia = criarDiaAtual().getId();
        // Garante que o dia tenha lançamento para poder ser encerrado no meio da leitura.
        registrarVenda(dia, "1.00", "PIX");
        ExecutorService pool = Executors.newFixedThreadPool(5);
        CountDownLatch largada = new CountDownLatch(1);
        AtomicBoolean lendo = new AtomicBoolean(true);
        ConcurrentLinkedQueue<ResumoDiaDTO> leituras = new ConcurrentLinkedQueue<>();
        List<Future<?>> escritores = new ArrayList<>();

        try {
            escritores.add(pool.submit(() -> {
                largada.await();
                for (int i = 0; i < 25; i++) {
                    registrarVenda(dia, "10.00", "DINHEIRO");
                }
                return null;
            }));
            escritores.add(pool.submit(() -> {
                largada.await();
                String[] formas = {"PIX", "CARTAO_CREDITO", "CARTAO_DEBITO", "VOUCHER_VR", "PAGO_ONLINE_APP"};
                for (int i = 0; i < 25; i++) {
                    registrarVenda(dia, "3.33", formas[i % formas.length]);
                }
                return null;
            }));
            escritores.add(pool.submit(() -> {
                largada.await();
                for (int i = 0; i < 25; i++) {
                    registrarSaida(dia, "2.00", "SANGRIA", "GAVETA");
                    registrarSaida(dia, "1.50", "PAGAMENTO_MOTOBOY", i % 2 == 0 ? "GAVETA" : "CONTA_PIX");
                }
                return null;
            }));
            Future<?> leitor = pool.submit(() -> {
                largada.await();
                while (lendo.get()) {
                    ResumoDiaDTO r = resumo(dia).getBody();
                    if (r != null) {
                        leituras.add(r);
                    }
                }
                return null;
            });

            largada.countDown();
            Thread.sleep(300);
            // Desde a HU-008 o fechamento recusa (422) quando um lançamento entra entre a
            // conferência e a confirmação; com gravações contínuas, confere e tenta de novo.
            int statusFechamento = 0;
            for (int tentativa = 0; tentativa < 20 && statusFechamento != 200; tentativa++) {
                statusFechamento = encerrar(dia.toString()).getStatusCode().value();
            }
            assertEquals(200, statusFechamento);
            for (Future<?> escritor : escritores) {
                escritor.get(60, TimeUnit.SECONDS);
            }
            lendo.set(false);
            leitor.get(30, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }

        ResumoDiaDTO finalDoDia = resumo(dia).getBody();
        assertEquals("ENCERRADO", finalDoDia.estado());
        conferirRelacoes(finalDoDia);
        assertFalse(leituras.isEmpty());
        for (ResumoDiaDTO r : leituras) {
            conferirRelacoes(r);
            assertEquals(dia, r.diaId());
            if ("ENCERRADO".equals(r.estado())) {
                // Depois do fechamento o dia não muda: toda leitura com o dia já
                // encerrado traz exatamente as somas finais.
                assertEquals(finalDoDia, r);
            } else {
                assertTrue(v(r.totalEntradas()).compareTo(v(finalDoDia.totalEntradas())) <= 0);
                assertTrue(v(r.saidasDaGaveta()).compareTo(v(finalDoDia.saidasDaGaveta())) <= 0);
            }
        }
    }
}
