package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

class FechamentoConcorrenciaIT extends DiaIntegrationTestBase {

    private Map<String, String> confirmacao(String id) {
        return corpo("diaId", id, "valorContado", "55.00", "valorEsperado", "55.00");
    }

    @Test
    void vendaEmDinheiroEntreConferenciaEConfirmacaoDesatualiza() {
        DiaDTO dia = diaDoExemplo();
        String id = dia.getId().toString();
        assertEquals("55.00", conferir(corpo("diaId", id, "valorContado", "55")).getBody().get("valorEsperado"));

        registrarVenda(dia.getId(), "10.00", "DINHEIRO");
        ResponseEntity<Map> resposta = encerrarCom(confirmacao(id));

        assertEquals(422, resposta.getStatusCode().value());
        assertEquals(FechamentoMensagens.CONFERENCIA_DESATUALIZADA, resposta.getBody().get("mensagem"));
        assertEquals("EM_ANDAMENTO", estadoDoDia(dia.getId()));
        assertEquals(Arrays.asList(null, null, null, null), valoresConferenciaDoDia(dia.getId()));
        assertEquals(1L, contarDias());
    }

    @Test
    void vendaPorPixEntreConferenciaEConfirmacaoNaoImpede() {
        DiaDTO dia = diaDoExemplo();
        String id = dia.getId().toString();
        conferir(corpo("diaId", id, "valorContado", "55"));

        registrarVenda(dia.getId(), "10.00", "PIX");

        assertEquals(200, encerrarCom(confirmacao(id)).getStatusCode().value());
    }

    @Test
    void vendaEmParaleloComAConfirmacaoNuncaGravaDiferencaDiferente() throws Exception {
        for (int rodada = 0; rodada < 5; rodada++) {
            limparTabelas();
            DiaDTO dia = diaDoExemplo();
            String id = dia.getId().toString();

            List<ResponseEntity<Map>> respostas = emParalelo(
                    () -> encerrarCom(confirmacao(id)),
                    () -> registrarVenda(dia.getId(), "10.00", "DINHEIRO"));
            ResponseEntity<Map> encerramento = respostas.get(0);
            ResponseEntity<Map> venda = respostas.get(1);

            if (encerramento.getStatusCode().value() == 200) {
                assertEquals(422, venda.getStatusCode().value());
                assertEquals(DiaMensagens.DIA_ENCERRADO, venda.getBody().get("mensagem"));
                assertEquals(List.of("0.00", "55.00", "55.00", "0.00"), valoresConferenciaDoDia(dia.getId()));
            } else {
                assertEquals(FechamentoMensagens.CONFERENCIA_DESATUALIZADA, encerramento.getBody().get("mensagem"));
                assertTrue(venda.getStatusCode().is2xxSuccessful());
                assertEquals("EM_ANDAMENTO", estadoDoDia(dia.getId()));
            }
        }
    }

    @Test
    void duasConfirmacoesSimultaneasEncerramUmaVez() throws Exception {
        DiaDTO dia = diaDoExemplo();
        String id = dia.getId().toString();

        List<ResponseEntity<Map>> respostas = emParalelo(
                () -> encerrarCom(confirmacao(id)), () -> encerrarCom(confirmacao(id)));

        assertEquals(1, respostas.stream().filter(r -> r.getStatusCode().value() == 200).count());
        ResponseEntity<Map> recusa = respostas.stream().filter(r -> r.getStatusCode().value() == 422)
                .findFirst().orElseThrow();
        assertEquals(DiaMensagens.DIA_JA_ENCERRADO, recusa.getBody().get("mensagem"));
        assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM dia WHERE estado = 'ENCERRADO'", Long.class));
    }

    @SafeVarargs
    private List<ResponseEntity<Map>> emParalelo(Supplier<ResponseEntity<Map>>... chamadas) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(chamadas.length);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            List<Future<ResponseEntity<Map>>> futuros = new ArrayList<>();
            for (Supplier<ResponseEntity<Map>> chamada : chamadas) {
                futuros.add(pool.submit(() -> {
                    largada.await();
                    return chamada.get();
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
