package br.com.beneditofogao.business.sessao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Tentativas erradas simultâneas (HU-013, cenário 21): a trava da linha de
 * {@code controle_login} faz cada tentativa contar uma vez, e o bloqueio começa uma
 * única vez, na quinta.
 */
class LoginBloqueioConcorrenciaIT extends AbstractIntegrationTest {

    private static final int TENTATIVAS = 10;

    private ListAppender<ILoggingEvent> logs;

    @BeforeEach
    void ouvirLogs() {
        logs = new ListAppender<>();
        logs.start();
        ((Logger) LoggerFactory.getLogger(SessaoService.class)).addAppender(logs);
    }

    @AfterEach
    void soltarLogs() {
        ((Logger) LoggerFactory.getLogger(SessaoService.class)).detachAppender(logs);
    }

    @Test
    void cenario21DezTentativasErradasSimultaneasContamUmaVezCada() throws Exception {
        assertEquals(0, jdbc.queryForObject("SELECT falhas_seguidas FROM controle_login WHERE id = 1", Integer.class));
        OffsetDateTime antes = agora();

        List<ResponseEntity<Map>> respostas = errarEmParalelo();

        OffsetDateTime depois = agora();
        assertEquals(4, respostas.stream().filter(r -> r.getStatusCode().value() == 401).count());
        List<ResponseEntity<Map>> bloqueios = respostas.stream().filter(r -> r.getStatusCode().value() == 429)
                .toList();
        assertEquals(6, bloqueios.size());
        for (ResponseEntity<Map> bloqueio : bloqueios) {
            String retryAfter = bloqueio.getHeaders().getFirst(HttpHeaders.RETRY_AFTER);
            assertNotNull(retryAfter);
            long segundos = Long.parseLong(retryAfter);
            assertTrue(segundos >= 1 && segundos <= 30, retryAfter);
        }
        assertTrue(bloqueios.stream().anyMatch(r -> "30".equals(r.getHeaders().getFirst(HttpHeaders.RETRY_AFTER))));

        List<String> inicios = logs.list.stream().map(ILoggingEvent::getFormattedMessage)
                .filter(m -> m.startsWith("Login bloqueado por")).toList();
        assertEquals(List.of("Login bloqueado por 30 segundos."), inicios);

        assertEquals(0, jdbc.queryForObject("SELECT falhas_seguidas FROM controle_login WHERE id = 1", Integer.class));
        OffsetDateTime fim = jdbc.queryForObject("SELECT bloqueado_ate FROM controle_login WHERE id = 1",
                OffsetDateTime.class);
        assertNotNull(fim);
        assertFalse(fim.isBefore(antes.plusSeconds(30).minusNanos(1_000)), fim.toString());
        assertFalse(fim.isAfter(depois.plusSeconds(30)), fim.toString());
    }

    private List<ResponseEntity<Map>> errarEmParalelo() throws Exception {
        TestRestTemplate cliente = restTemplateSemSessao();
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, String>> pedido = new HttpEntity<>(
                Map.of("usuario", USUARIO_TESTE, "senha", "senha-errada"), cabecalhos);
        ExecutorService pool = Executors.newFixedThreadPool(TENTATIVAS);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            List<Future<ResponseEntity<Map>>> futuros = new ArrayList<>();
            for (int i = 0; i < TENTATIVAS; i++) {
                futuros.add(pool.submit(() -> {
                    largada.await();
                    return cliente.postForEntity(url("/api/v1/sessao"), pedido, Map.class);
                }));
            }
            largada.countDown();
            List<ResponseEntity<Map>> respostas = new ArrayList<>();
            for (Future<ResponseEntity<Map>> futuro : futuros) {
                respostas.add(futuro.get(30, TimeUnit.SECONDS));
            }
            return respostas;
        } finally {
            pool.shutdownNow();
        }
    }
}
