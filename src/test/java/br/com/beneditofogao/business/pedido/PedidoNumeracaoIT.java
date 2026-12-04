package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/** Cenários 13 e 15 do guia rápido, nos passos de API. */
class PedidoNumeracaoIT extends PedidoIntegrationTestBase {

    private int numero(Long dia, String cliente) {
        ResponseEntity<PedidoDTO> resposta = registrar(dia, pedidoPix(cliente, "8.00", item(sucoNatural, 1)));
        assertEquals(201, resposta.getStatusCode().value());
        return resposta.getBody().getNumero();
    }

    @Test
    void numeraEmSequenciaERecomecaNoDiaNovo() {
        Long dia = diaAtual();

        assertEquals(1, numero(dia, "Ana"));
        assertEquals(2, numero(dia, "Bia"));
        assertEquals(3, numero(dia, "Caio"));
        assertEquals("Pedido 3, Caio", jdbc.queryForObject(
                "SELECT descricao FROM lancamento WHERE dia_id = ? ORDER BY id DESC LIMIT 1", String.class, dia));

        Long novo = encerrar(dia).getBody().diaEmAndamento().getId();

        assertEquals(1, numero(novo, "Duda"));
    }

    @Test
    void diaIniciadoOntemEAindaEmAndamentoContinuaANumeracao() {
        Long ontem = jdbc.queryForObject("""
                INSERT INTO dia (data_inicio, hora_inicio, estado, data_hora_criacao, ativo)
                VALUES (?, '08:00', 'EM_ANDAMENTO', now(), true)
                RETURNING id
                """, Long.class, LocalDate.now().minusDays(1));
        assertEquals(1, numero(ontem, "Ana"));
        assertEquals(2, numero(ontem, "Bia"));

        assertEquals(ontem, diaAtual());
        assertEquals(3, numero(diaAtual(), "Caio"));
    }

    @Test
    void dezRegistrosSimultaneosRecebemUmADezSemRepeticao() throws Exception {
        Long dia = diaAtual();
        ExecutorService executor = Executors.newFixedThreadPool(10);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            List<Future<ResponseEntity<PedidoDTO>>> respostas = new ArrayList<>();
            for (int i = 0; i < 10; i++) {
                String cliente = "Cliente " + i;
                Callable<ResponseEntity<PedidoDTO>> tarefa = () -> {
                    largada.await();
                    return registrar(dia, pedidoPix(cliente, "8.00", item(sucoNatural, 1)));
                };
                respostas.add(executor.submit(tarefa));
            }
            largada.countDown();

            List<Integer> numeros = new ArrayList<>();
            for (Future<ResponseEntity<PedidoDTO>> resposta : respostas) {
                ResponseEntity<PedidoDTO> r = resposta.get(60, TimeUnit.SECONDS);
                assertEquals(201, r.getStatusCode().value());
                numeros.add(r.getBody().getNumero());
            }
            numeros.sort(Integer::compareTo);
            assertEquals(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10), numeros);
            assertEquals(10L, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM lancamento WHERE dia_id = ? AND origem = 'PEDIDO'", Long.class, dia));
            assertEquals(10L, jdbc.queryForObject(
                    "SELECT COUNT(DISTINCT numero) FROM pedido WHERE dia_id = ?", Long.class, dia));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void pedidoComVendaEstornadaContinuaOcupandoONumero() {
        Long dia = diaAtual();
        PedidoDTO primeiro = registrar(dia, pedidoPix("Ana", "8.00", item(sucoNatural, 1))).getBody();
        assertEquals(2, numero(dia, "Bia"));

        assertEquals(200, restTemplate.postForEntity(url("/api/v1/dias/" + dia + "/lancamentos/"
                + primeiro.getLancamentoId() + "/estorno"), null, java.util.Map.class).getStatusCode().value());

        assertEquals(3, numero(dia, "Caio"));
        assertEquals(1, jdbc.queryForObject("SELECT numero FROM pedido WHERE id = ?", Integer.class,
                primeiro.getId()));
    }
}
