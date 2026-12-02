package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.dia.DiaDTO;
import br.com.beneditofogao.business.dia.EncerramentoDiaDTO;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/**
 * Regressão de concorrência do estorno: a trava do dia serializa dois estornos da
 * mesma movimentação e o estorno com o fechamento do dia.
 */
class LancamentoEstornoConcorrenciaIT extends LancamentoIntegrationTestBase {

    @Test
    void doisEstornosSimultaneosGravamUmSo() throws Exception {
        Long diaId = criarDiaAtual().getId();
        Long venda = registrar(diaId, vendaValida()).getBody().getId();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            Future<ResponseEntity<Map>> primeiro = executor.submit(() -> {
                largada.await();
                return estornar(diaId, venda);
            });
            Future<ResponseEntity<Map>> segundo = executor.submit(() -> {
                largada.await();
                return estornar(diaId, venda);
            });
            largada.countDown();

            List<Integer> status = List.of(
                    primeiro.get(30, TimeUnit.SECONDS).getStatusCode().value(),
                    segundo.get(30, TimeUnit.SECONDS).getStatusCode().value());

            assertTrue(status.contains(200), status.toString());
            assertTrue(status.contains(422), status.toString());
            ResponseEntity<Map> recusa = primeiro.get().getStatusCode().value() == 422
                    ? primeiro.get() : segundo.get();
            assertEquals("Esta movimentação já foi estornada.", recusa.getBody().get("mensagem"));
            assertNotNull(estornadoEm(venda));
            assertEquals(1L, contarLancamentos(diaId));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void oEstornoEntraAntesDoFechamentoOuERecusadoENuncaFicaNoDiaEncerrado() throws Exception {
        DiaDTO dia = criarDiaAtual();
        registrar(dia.getId(), venda("VENDA", "10.00", "WHATSAPP_BALCAO", "DINHEIRO", null));
        Long venda = registrar(dia.getId(), venda("VENDA", "20.00", "IFOOD", "PIX", null)).getBody().getId();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            Future<ResponseEntity<Map>> estorno = executor.submit(() -> {
                largada.await();
                return estornar(dia.getId(), venda);
            });
            Future<ResponseEntity<EncerramentoDiaDTO>> fechamento = executor.submit(() -> {
                largada.await();
                return encerrar(dia.getId());
            });
            largada.countDown();

            ResponseEntity<Map> respostaEstorno = estorno.get(30, TimeUnit.SECONDS);
            ResponseEntity<EncerramentoDiaDTO> respostaFechamento = fechamento.get(30, TimeUnit.SECONDS);

            assertEquals(200, respostaFechamento.getStatusCode().value());
            DiaDTO encerrado = historico().getBody().itens().get(0);
            assertEquals(dia.getId(), encerrado.getId());
            assertEquals(2L, encerrado.getTotalLancamentos());

            int status = respostaEstorno.getStatusCode().value();
            if (status == 200) {
                assertNotNull(estornadoEm(venda));
                assertEquals("10.00", encerrado.getTotalEntradas());
            } else {
                assertEquals(422, status);
                assertEquals("Este dia está encerrado e não aceita lançamentos. "
                        + "A tela foi atualizada para o dia em andamento.",
                        respostaEstorno.getBody().get("mensagem"));
                assertNull(estornadoEm(venda));
                assertEquals("30.00", encerrado.getTotalEntradas());
            }
            Long estornadosAposEncerrar = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM lancamento l JOIN dia d ON d.id = l.dia_id
                     WHERE l.estornado_em IS NOT NULL AND d.encerrado_em IS NOT NULL
                       AND l.estornado_em > d.encerrado_em
                    """, Long.class);
            assertEquals(0L, estornadosAposEncerrar);
        } finally {
            executor.shutdownNow();
        }
    }
}
