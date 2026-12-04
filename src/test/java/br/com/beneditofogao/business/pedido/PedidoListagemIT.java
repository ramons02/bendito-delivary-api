package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.dia.DiaMensagens;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.ResponseEntity;

/** Cenário 1 (passo 4), cenário 8 (passo 3) e cenário 9 (passo 1) do guia rápido: a lista do dia pela API. */
class PedidoListagemIT extends PedidoIntegrationTestBase {

    private static final Set<String> CAMPOS_DO_PEDIDO = Set.of("id", "diaId", "numero", "registradoEm", "cliente",
            "telefone", "observacao", "canal", "formaPagamento", "total", "valorRecebido", "troco", "lancamentoId",
            "cancelado", "canceladoEm", "itens");

    @SuppressWarnings("unchecked")
    private Map<String, Object> registrarComoMapa(Long dia, Map<String, Object> corpo) {
        ResponseEntity<Map> resposta = restTemplate.postForEntity(url(pedidos(dia)), json(corpo), Map.class);
        assertEquals(201, resposta.getStatusCode().value(), String.valueOf(resposta.getBody()));
        return resposta.getBody();
    }

    @Test
    void listaOsPedidosDoMaisRecenteParaOMaisAntigoComTodosOsCampos() {
        Long dia = diaAtual();
        Map<String, Object> ana = registrarComoMapa(dia, pedidoDoContrato());
        Map<String, Object> bruno = registrarComoMapa(dia,
                pedidoDinheiro("Bruno", "20.00", "20.00", item(marmitaPequena, 1)));
        Map<String, Object> carla = registrarComoMapa(dia,
                pedidoPix("Carla", "36.00", item(marmitaGrande, 1), item(sucoNatural, 1)));

        ResponseEntity<Map> resposta = listar(dia);

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(Set.of("diaId", "estado", "itens"), resposta.getBody().keySet());
        assertEquals(dia, ((Number) resposta.getBody().get("diaId")).longValue());
        assertEquals("EM_ANDAMENTO", resposta.getBody().get("estado"));
        List<Map<String, Object>> itens = itensDaLista(resposta);
        assertEquals(List.of(carla, bruno, ana), itens);
        for (Map<String, Object> pedido : itens) {
            assertEquals(CAMPOS_DO_PEDIDO, pedido.keySet());
            assertEquals(Boolean.FALSE, pedido.get("cancelado"));
            assertTrue(pedido.containsKey("canceladoEm"));
            assertNull(pedido.get("canceladoEm"));
        }
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> itensDaCarla = (List<Map<String, Object>>) itens.get(0).get("itens");
        assertEquals(List.of("Marmita grande", "Suco natural"), itensDaCarla.stream().map(i -> i.get("nome")).toList());
    }

    @Test
    void noMesmoInstanteONumeroMaiorVemPrimeiro() {
        Long dia = diaAtual();
        PedidoDTO primeiro = registrar(dia, pedidoPix("Ana", "28.00", item(marmitaGrande, 1))).getBody();
        PedidoDTO segundo = registrar(dia, pedidoPix("Bia", "20.00", item(marmitaPequena, 1))).getBody();
        PedidoDTO terceiro = registrar(dia, pedidoPix("Caio", "8.00", item(sucoNatural, 1))).getBody();
        jdbc.update("UPDATE pedido SET registrado_em = ? WHERE id IN (?, ?)",
                OffsetDateTime.parse("2030-01-01T12:00:00-03:00"), primeiro.getId(), segundo.getId());

        List<Map<String, Object>> itens = itensDaLista(listar(dia));

        assertEquals(List.of(2, 1, 3), itens.stream().map(p -> ((Number) p.get("numero")).intValue()).toList());
        assertEquals(terceiro.getId(), ((Number) itens.get(2).get("id")).longValue());
    }

    @Test
    void pedidoComAVendaEstornadaNoBancoVemCancelado() {
        Long dia = diaAtual();
        PedidoDTO cancelado = registrar(dia, pedidoPix("Ana", "28.00", item(marmitaGrande, 1))).getBody();
        PedidoDTO ativo = registrar(dia, pedidoPix("Bia", "20.00", item(marmitaPequena, 1))).getBody();
        jdbc.update("UPDATE lancamento SET estornado_em = ? WHERE id = ?",
                OffsetDateTime.parse("2026-12-01T16:05:00Z"), cancelado.getLancamentoId());

        List<Map<String, Object>> itens = itensDaLista(listar(dia));

        Map<String, Object> linhaAtiva = itens.get(0);
        Map<String, Object> linhaCancelada = itens.get(1);
        assertEquals(ativo.getId(), ((Number) linhaAtiva.get("id")).longValue());
        assertEquals(Boolean.FALSE, linhaAtiva.get("cancelado"));
        assertEquals(Boolean.TRUE, linhaCancelada.get("cancelado"));
        String canceladoEm = (String) linhaCancelada.get("canceladoEm");
        assertNotNull(canceladoEm);
        assertEquals(estornadoEm(cancelado.getLancamentoId()).toInstant(),
                OffsetDateTime.parse(canceladoEm).toInstant());
        assertEquals("28.00", linhaCancelada.get("total"));
    }

    @Test
    void diaSemPedidosDevolveListaVazia() {
        Long dia = diaAtual();

        ResponseEntity<Map> resposta = listar(dia);

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(List.of(), resposta.getBody().get("itens"));
    }

    @Test
    void pedidosDeOutroDiaFicamFora() {
        Long anterior = diaAtual();
        registrar(anterior, pedidoPix("Ana", "28.00", item(marmitaGrande, 1)));
        assertEquals(200, encerrar(anterior).getStatusCode().value());
        Long dia = diaAtual();
        PedidoDTO doDia = registrar(dia, pedidoPix("Bia", "20.00", item(marmitaPequena, 1))).getBody();

        List<Map<String, Object>> itens = itensDaLista(listar(dia));

        assertEquals(1, itens.size());
        assertEquals(doDia.getId(), ((Number) itens.get(0).get("id")).longValue());
        assertEquals(1, itensDaLista(listar(anterior)).size());
    }

    @Test
    void diaEncerradoResponde200ComEstadoEncerrado() {
        Long dia = diaAtual();
        registrar(dia, pedidoPix("Ana", "28.00", item(marmitaGrande, 1)));
        assertEquals(200, encerrar(dia).getStatusCode().value());

        ResponseEntity<Map> resposta = listar(dia);

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals("ENCERRADO", resposta.getBody().get("estado"));
        assertEquals(1, itensDaLista(resposta).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "+17", "-1", "99999999999999999999", "inexistente"})
    void diaInvalidoOuInexistenteResponde404(String diaId) {
        Long dia = diaAtual();
        String caminho = switch (diaId) {
            case "+17" -> "+" + dia;
            case "inexistente" -> String.valueOf(dia + 999);
            default -> diaId;
        };

        assertRecusaNegocio(listar(caminho), 404, DiaMensagens.DIA_NAO_ENCONTRADO);
    }

    @Test
    void zerosAEsquerdaSaoOMesmoDia() {
        Long dia = diaAtual();
        registrar(dia, pedidoPix("Ana", "28.00", item(marmitaGrande, 1)));

        ResponseEntity<Map> resposta = listar("00" + dia);

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(dia, ((Number) resposta.getBody().get("diaId")).longValue());
        assertEquals(itensDaLista(listar(dia)), itensDaLista(resposta));
    }

    @Test
    void aListaNaoAlteraNada() {
        Long dia = diaAtual();
        registrar(dia, pedidoDoContrato());
        registrar(dia, pedidoPix("Bia", "20.00", item(marmitaPequena, 1)));
        List<Map<String, Object>> antes = fotografia();

        listar(dia);
        listar("abc");
        listar(dia + 999);

        assertEquals(antes, fotografia());
    }
}
