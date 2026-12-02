package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class LancamentoSaidaControllerIT extends LancamentoIntegrationTestBase {

    @Test
    void registraSaidaCompletaComOsCamposDaVendaNulos() {
        DiaDTO dia = criarDiaAtual();

        var resposta = registrar(dia.getId(), saidaValida());

        assertEquals(HttpStatus.CREATED, resposta.getStatusCode());
        LancamentoDTO saida = resposta.getBody();
        assertNotNull(saida);
        assertNotNull(saida.getId());
        assertEquals(dia.getId(), saida.getDiaId());
        assertEquals("SAIDA", saida.getTipo());
        assertEquals("60.00", saida.getValor());
        assertEquals("PAGAMENTO_MOTOBOY", saida.getCategoria());
        assertEquals("CONTA_PIX", saida.getOrigemRecurso());
        assertEquals("Diária", saida.getDescricao());
        assertEquals("MANUAL", saida.getOrigem());
        assertNull(saida.getCanal());
        assertNull(saida.getFormaPagamento());
        assertNull(saida.getValorRecebido());
        assertNull(saida.getTroco());
        assertFalse(saida.isEstornado());
        assertNull(saida.getEstornadoEm());

        OffsetDateTime registrado = OffsetDateTime.parse(saida.getRegistradoEm());
        assertTrue(Duration.between(registrado, OffsetDateTime.now(ZoneId.of("America/Sao_Paulo")))
                .abs().getSeconds() <= 10, "o horário deve ser o do servidor");

        Map<String, Object> linha = ultimoLancamento(dia.getId());
        assertEquals("SAIDA", linha.get("tipo"));
        assertEquals("PAGAMENTO_MOTOBOY", linha.get("categoria"));
        assertEquals("CONTA_PIX", linha.get("origem_recurso"));
        assertEquals("MANUAL", linha.get("origem"));
    }

    @Test
    void aceitaCadaCategoriaECadaOrigem() {
        DiaDTO dia = criarDiaAtual();
        int registradas = 0;
        for (CategoriaSaida categoria : CategoriaSaida.values()) {
            for (OrigemRecurso origem : OrigemRecurso.values()) {
                if (categoria == CategoriaSaida.SANGRIA && origem == OrigemRecurso.CONTA_PIX) {
                    continue;
                }
                var resposta = registrar(dia.getId(), saida("10.00", categoria.name(), origem.name(), null));
                assertEquals(HttpStatus.CREATED, resposta.getStatusCode(), categoria + " " + origem);
                assertEquals(categoria.name(), resposta.getBody().getCategoria());
                assertEquals(origem.name(), resposta.getBody().getOrigemRecurso());
                registradas++;
            }
        }
        assertEquals(registradas, contarLancamentos(dia.getId()));
    }

    @Test
    void descricaoAusenteOuSoComEspacosEGravadaComoNula() {
        DiaDTO dia = criarDiaAtual();

        registrar(dia.getId(), saida("10.00", "COMPRA_INSUMOS", "GAVETA", null));
        assertNull(descricaoDoUltimoLancamento(dia.getId()));

        var resposta = registrar(dia.getId(), saida("10.00", "COMPRA_INSUMOS", "GAVETA", "    "));
        assertNull(resposta.getBody().getDescricao());
        assertNull(descricaoDoUltimoLancamento(dia.getId()));
    }

    @Test
    void valorComEspacosNasPontasEAceitoEGravadoSemEles() {
        DiaDTO dia = criarDiaAtual();

        var resposta = registrar(dia.getId(), saida("  25.40  ", "COMPRA_EMERGENCIAL", "GAVETA", null));

        assertEquals(HttpStatus.CREATED, resposta.getStatusCode());
        assertEquals("25.40", resposta.getBody().getValor());
        assertEquals("25.40", valorDoUltimoLancamento(dia.getId()));
    }

    @Test
    void aceitaOsValoresDeBorda() {
        DiaDTO dia = criarDiaAtual();

        var minimo = registrar(dia.getId(), saida("0.01", "OUTRAS_DESPESAS", "GAVETA", null));
        var maximo = registrar(dia.getId(), saida("99999.99", "OUTRAS_DESPESAS", "CONTA_PIX", null));

        assertEquals(HttpStatus.CREATED, minimo.getStatusCode());
        assertEquals(HttpStatus.CREATED, maximo.getStatusCode());
        assertEquals("0.01", minimo.getBody().getValor());
        assertEquals("99999.99", maximo.getBody().getValor());
    }

    @Test
    void duasSaidasIguaisEmSequenciaSaoGravadasSeparadas() {
        DiaDTO dia = criarDiaAtual();

        var primeira = registrar(dia.getId(), saidaValida());
        var segunda = registrar(dia.getId(), saidaValida());

        assertEquals(HttpStatus.CREATED, primeira.getStatusCode());
        assertEquals(HttpStatus.CREATED, segunda.getStatusCode());
        assertTrue(!primeira.getBody().getId().equals(segunda.getBody().getId()));
        assertEquals(2L, contarLancamentos(dia.getId()));
    }
}
