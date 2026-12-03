package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.dia.DiaDTO;
import br.com.beneditofogao.business.dia.EncerramentoDiaDTO;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

class LancamentoSaidaCorridaFechamentoIT extends LancamentoIntegrationTestBase {

    @Test
    void aSaidaEntraAntesDoFechamentoOuERecusadaENuncaFicaNoDiaEncerrado() throws Exception {
        correr(saida("15.00", "COMPRA_INSUMOS", "GAVETA", null), "15.00", "0.00");
    }

    @Test
    void aVendaQueAgoraPassaPorRegistrarTambemNuncaFicaNoDiaEncerrado() throws Exception {
        correr(venda("VENDA", "20.00", "IFOOD", "PIX", null), "0.00", "20.00");
    }

    /**
     * Uma venda inicial deixa o dia fechável. O lançamento simultâneo entra antes do
     * fechamento e conta nos valores do dia encerrado, ou é recusado.
     */
    private void correr(Map<String, Object> lancamento, String despesaSeEntrar, String entradaExtraSeEntrar)
            throws Exception {
        DiaDTO dia = criarDiaAtual();
        assertEquals(201, registrar(dia.getId(),
                venda("VENDA", "10.00", "IFOOD", "PIX", null)).getStatusCode().value());

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            Future<ResponseEntity<LancamentoDTO>> simultaneo = executor.submit(() -> {
                largada.await();
                return registrar(dia.getId(), lancamento);
            });
            Future<ResponseEntity<EncerramentoDiaDTO>> fechamento = executor.submit(() -> {
                largada.await();
                // Uma saída da gaveta entre a conferência e a confirmação desatualiza a
                // conferência (HU-008); a tela confere de novo, e o teste faz o mesmo.
                ResponseEntity<EncerramentoDiaDTO> primeira = encerrar(dia.getId());
                return primeira.getStatusCode().value() == 422 ? encerrar(dia.getId()) : primeira;
            });

            largada.countDown();

            int status = simultaneo.get(30, TimeUnit.SECONDS).getStatusCode().value();
            ResponseEntity<EncerramentoDiaDTO> respostaFechamento = fechamento.get(30, TimeUnit.SECONDS);

            assertEquals(200, respostaFechamento.getStatusCode().value());
            assertNotNull(respostaFechamento.getBody());
            Long novoDiaId = respostaFechamento.getBody().diaEmAndamento().getId();
            assertEquals(0L, contarLancamentos(novoDiaId));
            assertTrue(status == 201 || status == 422,
                    "o lançamento deve entrar antes do fechamento ou ser recusado, e nunca cair no dia novo");

            DiaDTO encerrado = historico().getBody().itens().get(0);
            assertEquals(dia.getId(), encerrado.getId());
            if (status == 201) {
                assertEquals(2L, contarLancamentos(dia.getId()));
                assertEquals(despesaSeEntrar, encerrado.getTotalDespesas());
                assertEquals(new java.math.BigDecimal("10.00").add(new java.math.BigDecimal(entradaExtraSeEntrar))
                        .toPlainString(), encerrado.getTotalEntradas());
            } else {
                assertEquals(1L, contarLancamentos(dia.getId()));
                assertEquals("0.00", encerrado.getTotalDespesas());
                assertEquals("10.00", encerrado.getTotalEntradas());
            }
        } finally {
            executor.shutdownNow();
        }
    }
}
