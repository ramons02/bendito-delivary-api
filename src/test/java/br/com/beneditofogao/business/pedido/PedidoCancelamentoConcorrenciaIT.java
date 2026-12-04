package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.dia.DiaMensagens;
import br.com.beneditofogao.business.dia.EncerramentoDiaDTO;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/**
 * Cenário 10 do guia rápido: a trava do dia serializa o cancelamento com outro
 * cancelamento, com o estorno pela listagem e com o fechamento do caixa.
 */
class PedidoCancelamentoConcorrenciaIT extends PedidoIntegrationTestBase {

    private static final String JA_CANCELADO = "Este pedido já foi cancelado.";
    private static final String JA_ESTORNADA = "Esta movimentação já foi estornada.";

    /** Dispara as duas chamadas juntas, depois de uma largada comum, e devolve as duas respostas. */
    private <A, B> Respostas<A, B> aoMesmoTempo(Callable<A> primeira, Callable<B> segunda) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            Future<A> a = executor.submit(() -> {
                largada.await();
                return primeira.call();
            });
            Future<B> b = executor.submit(() -> {
                largada.await();
                return segunda.call();
            });
            largada.countDown();
            return new Respostas<>(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }
    }

    private record Respostas<A, B>(A primeira, B segunda) {
    }

    @Test
    void doisCancelamentosSimultaneosGravamUmSo() throws Exception {
        Long dia = diaAtual();
        PedidoDTO pedido = registrar(dia, pedidoPix("Ana", "28.00", item(marmitaGrande, 1))).getBody();

        Respostas<ResponseEntity<Map>, ResponseEntity<Map>> respostas = aoMesmoTempo(
                () -> cancelar(dia, pedido.getId()), () -> cancelar(dia, pedido.getId()));

        List<Integer> status = List.of(respostas.primeira().getStatusCode().value(),
                respostas.segunda().getStatusCode().value());
        assertTrue(status.contains(200), status.toString());
        assertTrue(status.contains(422), status.toString());
        ResponseEntity<Map> recusa = respostas.primeira().getStatusCode().value() == 422
                ? respostas.primeira() : respostas.segunda();
        assertRecusaNegocio(recusa, 422, JA_CANCELADO);
        assertNotNull(estornadoEm(pedido.getLancamentoId()));
        assertEquals(1L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM lancamento WHERE estornado_em IS NOT NULL", Long.class));
    }

    @Test
    void cancelamentoEEstornoPelaListagemDaMesmaVendaGravamUmSo() throws Exception {
        Long dia = diaAtual();
        PedidoDTO pedido = registrar(dia, pedidoPix("Ana", "28.00", item(marmitaGrande, 1))).getBody();

        Respostas<ResponseEntity<Map>, ResponseEntity<Map>> respostas = aoMesmoTempo(
                () -> cancelar(dia, pedido.getId()), () -> estornarVenda(dia, pedido.getLancamentoId()));

        int cancelamento = respostas.primeira().getStatusCode().value();
        int estorno = respostas.segunda().getStatusCode().value();
        if (cancelamento == 200) {
            assertRecusaNegocio(respostas.segunda(), 422, JA_ESTORNADA);
        } else {
            assertEquals(200, estorno, String.valueOf(respostas.segunda().getBody()));
            assertRecusaNegocio(respostas.primeira(), 422, JA_CANCELADO);
        }
        assertNotNull(estornadoEm(pedido.getLancamentoId()));
        assertEquals(Boolean.TRUE, itensDaLista(listar(dia)).get(0).get("cancelado"));
    }

    @Test
    void cancelamentoEFechamentoTerminamComOCancelamentoAntesOuRecusado() throws Exception {
        Long dia = diaAtual();
        registrar(dia, pedidoPix("Ana", "56.00", item(marmitaGrande, 2)));
        PedidoDTO pedido = registrar(dia, pedidoPix("Bia", "20.00", item(marmitaPequena, 1))).getBody();

        Respostas<ResponseEntity<Map>, ResponseEntity<EncerramentoDiaDTO>> respostas = aoMesmoTempo(
                () -> cancelar(dia, pedido.getId()), () -> encerrar(dia));

        assertEquals(200, respostas.segunda().getStatusCode().value());
        Map<?, ?> resumo = restTemplate.getForEntity(url("/api/v1/dias/" + dia + "/resumo"), Map.class).getBody();
        assertEquals("ENCERRADO", resumo.get("estado"));
        int status = respostas.primeira().getStatusCode().value();
        if (status == 200) {
            assertNotNull(estornadoEm(pedido.getLancamentoId()));
            assertEquals("56.00", resumo.get("totalEntradas"));
        } else {
            assertRecusaNegocio(respostas.primeira(), 422, DiaMensagens.DIA_ENCERRADO);
            assertNull(estornadoEm(pedido.getLancamentoId()));
            assertEquals("76.00", resumo.get("totalEntradas"));
        }
        Long estornadosAposEncerrar = jdbc.queryForObject("""
                SELECT COUNT(*) FROM lancamento l JOIN dia d ON d.id = l.dia_id
                 WHERE l.estornado_em IS NOT NULL AND d.encerrado_em IS NOT NULL
                   AND l.estornado_em > d.encerrado_em
                """, Long.class);
        assertEquals(0L, estornadosAposEncerrar);
    }
}
