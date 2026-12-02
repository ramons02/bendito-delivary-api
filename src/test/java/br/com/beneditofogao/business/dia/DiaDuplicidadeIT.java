package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class DiaDuplicidadeIT extends AbstractIntegrationTest {

    private static final String BASE = "/api/v1/dias/atual";

    @BeforeEach
    void limparAntes() {
        limparTabelas();
    }

    @AfterEach
    void limparDepois() {
        limparTabelas();
    }

    @Test
    void chamadasSequenciaisNaoDuplicamODia() {
        DiaDTO primeiro = restTemplate.getForEntity(url(BASE), DiaDTO.class).getBody();

        for (int i = 0; i < 10; i++) {
            DiaDTO seguinte = restTemplate.getForEntity(url(BASE), DiaDTO.class).getBody();
            assertEquals(primeiro.getId(), seguinte.getId());
        }

        assertEquals(Long.valueOf(1L), jdbc.queryForObject("SELECT COUNT(*) FROM dia", Long.class));
    }

    @Test
    void chamadasSimultaneasNaoDuplicamODia() throws Exception {
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch largada = new CountDownLatch(1);
        List<Future<Long>> futuros = new ArrayList<>();

        try {
            for (int i = 0; i < threads; i++) {
                futuros.add(pool.submit(() -> {
                    largada.await();
                    var resp = restTemplate.getForEntity(url(BASE), DiaDTO.class);
                    assertEquals(HttpStatus.OK, resp.getStatusCode());
                    return resp.getBody().getId();
                }));
            }
            largada.countDown();

            Set<Long> ids = new HashSet<>();
            for (Future<Long> futuro : futuros) {
                ids.add(futuro.get(20, TimeUnit.SECONDS));
            }

            assertEquals(1, ids.size());
            assertEquals(Long.valueOf(1L), jdbc.queryForObject("SELECT COUNT(*) FROM dia", Long.class));
        } finally {
            pool.shutdownNow();
        }
    }

    private void limparTabelas() {
        jdbc.execute("DELETE FROM lancamento");
        jdbc.execute("DELETE FROM dia");
    }
}
