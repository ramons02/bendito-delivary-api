package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class DiaEncerramentoConcorrenteIT extends DiaIntegrationTestBase {

    @Test
    void duasTentativasSimultaneasProduzemUmEncerramentoSo() throws Exception {
        DiaDTO dia = criarDiaAtual();
        lancar(dia.getId(), "VENDA", "60.00");
        String diaId = dia.getId().toString();

        int threads = 2;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch largada = new CountDownLatch(1);
        List<Future<ResponseEntity<Map>>> futuros = new ArrayList<>();

        try {
            for (int i = 0; i < threads; i++) {
                futuros.add(pool.submit(() -> {
                    largada.await();
                    return encerrarComErro(diaId);
                }));
            }
            largada.countDown();

            List<ResponseEntity<Map>> respostas = new ArrayList<>();
            for (Future<ResponseEntity<Map>> futuro : futuros) {
                respostas.add(futuro.get(30, TimeUnit.SECONDS));
            }

            long sucessos = respostas.stream()
                    .filter(r -> r.getStatusCode().value() == 200).count();
            long recusas = respostas.stream()
                    .filter(r -> r.getStatusCode().value() == 422).count();
            assertEquals(1, sucessos);
            assertEquals(1, recusas);

            Map recusa = respostas.stream()
                    .filter(r -> r.getStatusCode().value() == 422)
                    .findFirst().orElseThrow().getBody();
            assertNotNull(recusa);
            assertEquals(DiaMensagens.DIA_JA_ENCERRADO, recusa.get("mensagem"));
        } finally {
            pool.shutdownNow();
        }

        assertEquals("ENCERRADO", estadoDoDia(dia.getId()));
        assertNotNull(encerradoEmDoDia(dia.getId()));
        assertEquals(2L, contarDias());
        assertEquals(1L, contarDiasEmAndamento());
        assertTrue(criarDiaAtual().getId() > dia.getId());
    }
}
