package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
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
 * Regressão do instante único (HU-009): listagens disparadas enquanto dias são
 * encerrados devolvem {@code historicoVazio}, itens e totais todos de antes ou
 * todos de depois de cada fechamento, nunca misturados.
 */
class HistoricoConcorrenciaIT extends DiaIntegrationTestBase {

    private static final int FECHAMENTOS = 4;

    private HistoricoDTO listar() {
        return restTemplate.getForEntity(url(ENCERRADOS), HistoricoDTO.class).getBody();
    }

    /**
     * Encerra pela conferência e confirmação. Desde a HU-008 o encerramento recusa
     * (422) quando um lançamento entra entre conferir e confirmar; aqui não há
     * gravação em paralelo, mas a recusa é tolerada com novas tentativas.
     */
    private void encerrarComTentativas(Long diaId) {
        int status = 0;
        for (int tentativa = 0; tentativa < 20 && status != 200; tentativa++) {
            status = encerrar(diaId.toString()).getStatusCode().value();
        }
        assertEquals(200, status);
    }

    @Test
    void listagemDuranteFechamentosEDeAntesOuDeDepois() throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        AtomicBoolean lendo = new AtomicBoolean(true);
        ConcurrentLinkedQueue<HistoricoDTO> leituras = new ConcurrentLinkedQueue<>();
        try {
            for (int rodada = 0; rodada < FECHAMENTOS; rodada++) {
                Long dia = criarDiaAtual().getId();
                registrarVenda(dia, "10.00", "DINHEIRO");
                registrarVenda(dia, "2.50", "PIX");
                registrarSaida(dia, "1.25", "SANGRIA", "GAVETA");
                registrarSaida(dia, "3.00", "COMPRA_INSUMOS", "CONTA_PIX");

                CountDownLatch antesDoFechamento = new CountDownLatch(3);
                CountDownLatch depoisDoFechamento = new CountDownLatch(3);
                AtomicBoolean fechado = new AtomicBoolean(false);
                lendo.set(true);
                Future<?> leitor = pool.submit(() -> {
                    while (lendo.get()) {
                        boolean jaFechado = fechado.get();
                        HistoricoDTO h = listar();
                        if (h != null) {
                            leituras.add(h);
                        }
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
                // Garante leituras depois do fechamento antes de parar o leitor.
                assertTrue(depoisDoFechamento.await(30, TimeUnit.SECONDS));
                lendo.set(false);
                leitor.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        HistoricoDTO finalDoHistorico = listar();
        assertEquals(FECHAMENTOS, finalDoHistorico.itens().size());
        assertTrue(leituras.size() >= FECHAMENTOS * 6);
        boolean viuVazio = false;
        for (HistoricoDTO h : leituras) {
            conferirCoerencia(h);
            int quantidade = h.itens().size();
            assertTrue(quantidade <= FECHAMENTOS);
            // Os itens lidos são exatamente os últimos fechados, iguais à leitura final.
            List<HistoricoItemDTO> esperado = finalDoHistorico.itens()
                    .subList(FECHAMENTOS - quantidade, FECHAMENTOS);
            assertEquals(esperado, h.itens());
            viuVazio |= h.historicoVazio();
        }
        assertTrue(viuVazio, "a primeira rodada deveria ter lido o histórico ainda vazio");
    }

    private static void conferirCoerencia(HistoricoDTO h) {
        assertEquals(h.itens().isEmpty(), h.historicoVazio(), "historicoVazio de outro instante: " + h);
        assertEquals(h.itens().size(), h.totais().quantidadeDias());
        BigDecimal entradas = BigDecimal.ZERO;
        BigDecimal despesas = BigDecimal.ZERO;
        BigDecimal sangrias = BigDecimal.ZERO;
        BigDecimal resultado = BigDecimal.ZERO;
        for (HistoricoItemDTO item : h.itens()) {
            entradas = entradas.add(new BigDecimal(item.totalEntradas()));
            despesas = despesas.add(new BigDecimal(item.totalDespesas()));
            sangrias = sangrias.add(new BigDecimal(item.totalSangrias()));
            resultado = resultado.add(new BigDecimal(item.resultado()));
        }
        assertEquals(entradas.setScale(2).toPlainString(), h.totais().totalEntradas());
        assertEquals(despesas.setScale(2).toPlainString(), h.totais().totalDespesas());
        assertEquals(sangrias.setScale(2).toPlainString(), h.totais().totalSangrias());
        assertEquals(resultado.setScale(2).toPlainString(), h.totais().resultado());
    }
}
