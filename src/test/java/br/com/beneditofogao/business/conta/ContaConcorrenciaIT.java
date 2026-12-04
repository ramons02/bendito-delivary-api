package br.com.beneditofogao.business.conta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.json.JsonMapper;

/**
 * Ações de conta ao mesmo tempo (HU-024, FR-022 e casos de borda): a trava de todas as contas
 * deixa uma ação depois da outra. Usuários com o prefixo {@code conc-}.
 */
class ContaConcorrenciaIT extends AbstractIntegrationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String SENHA = "senha-de-concorrencia";

    private static <T> List<T> aoMesmoTempo(List<Callable<T>> tarefas) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tarefas.size());
        CountDownLatch largada = new CountDownLatch(1);
        try {
            List<Future<T>> futuros = new ArrayList<>();
            for (Callable<T> tarefa : tarefas) {
                futuros.add(pool.submit(() -> {
                    largada.await();
                    return tarefa.call();
                }));
            }
            largada.countDown();
            List<T> resultados = new ArrayList<>();
            for (Future<T> futuro : futuros) {
                resultados.add(futuro.get(30, TimeUnit.SECONDS));
            }
            return resultados;
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void duasContasDesativandoUmaAOutraAoMesmoTempoDeixamUmaAtiva() throws Exception {
        Long contaA = criarConta("conc-a", SENHA);
        Long contaB = criarConta("conc-b", SENHA);
        String sessaoA = criarSessaoDaConta(contaA);
        String sessaoB = criarSessaoDaConta(contaB);

        List<ResponseEntity<String>> respostas = aoMesmoTempo(List.of(
                () -> comCookie(sessaoA).postForEntity(url("/api/v1/contas/" + contaB + "/desativacao"), null,
                        String.class),
                () -> comCookie(sessaoB).postForEntity(url("/api/v1/contas/" + contaA + "/desativacao"), null,
                        String.class)));

        List<Integer> situacoes = respostas.stream().map(r -> r.getStatusCode().value()).sorted().toList();
        assertEquals(List.of(200, 401), situacoes);
        long ativas = jdbc.queryForObject("SELECT COUNT(*) FROM conta_admin WHERE id IN (?, ?) AND ativo",
                Long.class, contaA, contaB);
        assertEquals(1, ativas);
        assertTrue(jdbc.queryForObject("SELECT COUNT(*) FROM conta_admin WHERE ativo", Long.class) >= 1);
    }

    @Test
    void duasCriacoesDoMesmoUsuarioAoMesmoTempoCriamUmaSo() throws Exception {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<String> pedido = new HttpEntity<>(JSON.writeValueAsString(
                Map.of("usuario", "conc-mesmo", "senha", SENHA, "confirmacao", SENHA)), cabecalhos);

        List<ResponseEntity<String>> respostas = aoMesmoTempo(List.of(
                () -> restTemplate.postForEntity(url("/api/v1/contas"), pedido, String.class),
                () -> restTemplate.postForEntity(url("/api/v1/contas"), pedido, String.class)));

        assertEquals(List.of(201, 400), respostas.stream().map(r -> r.getStatusCode().value()).sorted().toList());
        ResponseEntity<String> recusa = respostas.stream().filter(r -> r.getStatusCode().value() == 400)
                .findFirst().orElseThrow();
        assertEquals("[usuario] Este usuário já está em uso.", JSON.readValue(recusa.getBody(), Map.class)
                .get("message"));
        assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM conta_admin WHERE usuario = 'conc-mesmo'",
                Long.class));
    }
}
