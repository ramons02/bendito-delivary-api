package br.com.beneditofogao.business.cardapio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;

/** Restrições da V1 e da V12 por SQL direto, e a corrida de dois cadastros com o mesmo nome. */
class ItemCardapioRestricoesBancoIT extends ItemCardapioIntegrationTestBase {

    @Test
    void oBancoRecusaPrecoAcimaDoTeto() {
        assertThrows(DataIntegrityViolationException.class, () -> inserir("Caro", "100000.00", true));
        inserir("No teto", "99999.99", true);
        assertEquals(1, contarItens());
    }

    @Test
    void oBancoRecusaNomeComEspacosNasPontasOuVazio() {
        assertThrows(DataIntegrityViolationException.class, () -> inserir(" Marmita", "10.00", true));
        assertThrows(DataIntegrityViolationException.class, () -> inserir("Marmita ", "10.00", true));
        assertThrows(DataIntegrityViolationException.class, () -> inserir("", "10.00", true));
        assertEquals(0, contarItens());
    }

    @Test
    void oBancoRecusaPrecoZero() {
        assertThrows(DataIntegrityViolationException.class, () -> inserir("Grátis", "0.00", true));
    }

    @Test
    void oIndiceRecusaONomeIgualSemDiferenciarMaiusculas() {
        inserir("Marmita grande", "28.00", true);
        assertThrows(DataIntegrityViolationException.class, () -> inserir("MARMITA GRANDE", "30.00", false));
        assertEquals(1, contarItens());
    }

    @Test
    void doisCadastrosSimultaneosComOMesmoNomeGravamUmSo() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            Future<ResponseEntity<Map>> primeiro = executor.submit(() -> {
                largada.await();
                return criarComErro(corpo("Feijoada", "30.00"));
            });
            Future<ResponseEntity<Map>> segundo = executor.submit(() -> {
                largada.await();
                return criarComErro(corpo("Feijoada", "30.00"));
            });
            largada.countDown();

            ResponseEntity<Map> a = primeiro.get(30, TimeUnit.SECONDS);
            ResponseEntity<Map> b = segundo.get(30, TimeUnit.SECONDS);
            List<Integer> status = List.of(a.getStatusCode().value(), b.getStatusCode().value());

            assertTrue(status.contains(201), status.toString());
            assertTrue(status.contains(400), status.toString());
            ResponseEntity<Map> recusa = a.getStatusCode().value() == 400 ? a : b;
            assertEquals("[nome] Já existe um item com esse nome.", recusa.getBody().get("message"));
            assertEquals(1, contarItens());
        } finally {
            executor.shutdownNow();
        }
    }
}
