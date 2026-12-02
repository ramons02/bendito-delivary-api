package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.dia.DiaDTO;
import br.com.beneditofogao.business.dia.EncerramentoDiaDTO;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

class LancamentoCorridaFechamentoIT extends LancamentoIntegrationTestBase {

    @Test
    void aVendaEntraAntesDoFechamentoOuERecusadaENuncaFicaNoDiaEncerrado() throws Exception {
        DiaDTO dia = criarDiaAtual();
        var vendaInicial = venda("VENDA", "10.00", "WHATSAPP_BALCAO", "DINHEIRO", null);
        assertEquals(201, registrar(dia.getId(), vendaInicial).getStatusCode().value());

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            Future<ResponseEntity<LancamentoDTO>> vendaSimultanea = executor.submit(() -> {
                largada.await();
                var corpo = venda("VENDA", "20.00", "IFOOD", "PIX", null);
                return registrar(dia.getId(), corpo);
            });
            Future<ResponseEntity<EncerramentoDiaDTO>> fechamento = executor.submit(() -> {
                largada.await();
                return encerrar(dia.getId());
            });

            largada.countDown();

            ResponseEntity<LancamentoDTO> respostaVenda = vendaSimultanea.get(30, TimeUnit.SECONDS);
            ResponseEntity<EncerramentoDiaDTO> respostaFechamento = fechamento.get(30, TimeUnit.SECONDS);

            assertEquals(200, respostaFechamento.getStatusCode().value());
            assertNotNull(respostaFechamento.getBody());
            Long novoDiaId = respostaFechamento.getBody().diaEmAndamento().getId();
            assertEquals(0L, contarLancamentos(novoDiaId));

            int statusVenda = respostaVenda.getStatusCode().value();
            assertTrue(statusVenda == 201 || statusVenda == 422,
                    "a venda deve entrar antes do fechamento ou ser recusada, e nunca cair no dia novo");

            DiaDTO encerrado = historico().getBody().itens().get(0);
            assertEquals(dia.getId(), encerrado.getId());
            if (statusVenda == 201) {
                assertEquals(2L, contarLancamentos(dia.getId()));
                assertEquals("30.00", encerrado.getTotalEntradas());
            } else {
                assertEquals(422, statusVenda);
                assertEquals(1L, contarLancamentos(dia.getId()));
                assertEquals("10.00", encerrado.getTotalEntradas());
            }
        } finally {
            executor.shutdownNow();
        }
    }
}
