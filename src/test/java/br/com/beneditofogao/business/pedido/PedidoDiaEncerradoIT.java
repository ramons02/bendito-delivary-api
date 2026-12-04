package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.dia.DiaMensagens;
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

/** Cenário 12 e passo 2 do cenário 15 do guia rápido. */
class PedidoDiaEncerradoIT extends PedidoIntegrationTestBase {

    @Test
    void pedidoNoDiaEncerradoResponde422SemGravar() {
        Long dia = diaAtual();
        registrar(dia, pedidoPix("Ana", "8.00", item(sucoNatural, 1)));
        Long novo = encerrar(dia).getBody().diaEmAndamento().getId();
        List<Map<String, Object>> antes = fotografia();

        assertRecusaNegocio(registrarComErro(dia, pedidoPix("Bia", "8.00", item(sucoNatural, 1))), 422,
                DiaMensagens.DIA_ENCERRADO);
        assertEquals(antes, fotografia());

        // O próximo envio, com o dia novo, recebe o número 1.
        assertEquals(1, registrar(novo, pedidoPix("Bia", "8.00", item(sucoNatural, 1))).getBody().getNumero());
    }

    @Test
    void pedidoEFechamentoAoMesmoTempoNuncaFicamPelaMetade() throws Exception {
        Long dia = diaAtual();
        registrar(dia, pedidoPix("Ana", "8.00", item(sucoNatural, 1)));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            Future<ResponseEntity<Map>> pedido = executor.submit(() -> {
                largada.await();
                return registrarComErro(dia, pedidoPix("Bia", "28.00", item(marmitaGrande, 1)));
            });
            Future<ResponseEntity<EncerramentoDiaDTO>> fechamento = executor.submit(() -> {
                largada.await();
                return encerrar(dia);
            });
            largada.countDown();

            ResponseEntity<Map> respostaPedido = pedido.get(30, TimeUnit.SECONDS);
            ResponseEntity<EncerramentoDiaDTO> respostaFechamento = fechamento.get(30, TimeUnit.SECONDS);

            assertEquals(200, respostaFechamento.getStatusCode().value());
            Long novo = respostaFechamento.getBody().diaEmAndamento().getId();
            assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM lancamento WHERE dia_id = ?", Long.class, novo));
            assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM pedido WHERE dia_id = ?", Long.class, novo));

            int status = respostaPedido.getStatusCode().value();
            assertTrue(status == 201 || status == 422, "o pedido entra antes do fechamento ou é recusado");
            long esperado = status == 201 ? 2L : 1L;
            assertEquals(esperado, contar("pedido"));
            assertEquals(esperado, contar("item_pedido"));
            assertEquals(esperado, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM lancamento WHERE dia_id = ? AND origem = 'PEDIDO'", Long.class, dia));
            String totalEntradas = jdbc.queryForObject(
                    "SELECT COALESCE(SUM(valor), 0)::text FROM lancamento WHERE dia_id = ?", String.class, dia);
            assertEquals(status == 201 ? "36.00" : "8.00", totalEntradas);
            if (status == 422) {
                assertEquals(DiaMensagens.DIA_ENCERRADO, respostaPedido.getBody().get("mensagem"));
            }
        } finally {
            executor.shutdownNow();
        }
    }
}
