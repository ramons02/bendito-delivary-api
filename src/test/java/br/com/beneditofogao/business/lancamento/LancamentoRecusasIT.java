package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LancamentoRecusasIT extends LancamentoIntegrationTestBase {

    @Test
    void recusaTipoAusente() {
        assertRecusaCampo(venda(null, "32.50", "WHATSAPP_BALCAO", "DINHEIRO", null),
                "tipo", MensagensLancamento.TIPO_INVALIDO);
    }

    @Test
    void recusaTipoInexistente() {
        // Desde a HU-005, SAIDA é um tipo aceito: o exemplo de tipo inválido é OUTRO.
        assertRecusaCampo(venda("OUTRO", "32.50", "WHATSAPP_BALCAO", "DINHEIRO", null),
                "tipo", MensagensLancamento.TIPO_INVALIDO);
    }

    @Test
    void recusaValorAusente() {
        assertRecusaCampo(venda("VENDA", null, "WHATSAPP_BALCAO", "DINHEIRO", null),
                "valor", MensagensLancamento.VALOR_INVALIDO);
    }

    @Test
    void recusaValorComFormatoInvalido() {
        for (String valor : new String[] {"abc", "1e3", "+5", "10,50"}) {
            assertRecusaCampo(venda("VENDA", valor, "WHATSAPP_BALCAO", "DINHEIRO", null),
                    "valor", MensagensLancamento.VALOR_INVALIDO);
        }
    }

    @Test
    void recusaValorComMaisDeDuasCasasDecimais() {
        assertRecusaCampo(venda("VENDA", "10.555", "WHATSAPP_BALCAO", "DINHEIRO", null),
                "valor", MensagensLancamento.VALOR_CASAS_DECIMAIS);
    }

    @Test
    void recusaValorZeroOuNegativo() {
        for (String valor : new String[] {"0.00", "-5.00"}) {
            assertRecusaCampo(venda("VENDA", valor, "WHATSAPP_BALCAO", "DINHEIRO", null),
                    "valor", MensagensLancamento.VALOR_MAIOR_QUE_ZERO);
        }
    }

    @Test
    void recusaValorAcimaDoLimite() {
        assertRecusaCampo(venda("VENDA", "100000.00", "WHATSAPP_BALCAO", "DINHEIRO", null),
                "valor", MensagensLancamento.VALOR_ACIMA_DO_LIMITE);
    }

    @Test
    void recusaCanalAusente() {
        assertRecusaCampo(venda("VENDA", "32.50", null, "DINHEIRO", null),
                "canal", MensagensLancamento.CANAL_OBRIGATORIO);
    }

    @Test
    void recusaCanalForaDaLista() {
        assertRecusaCampo(venda("VENDA", "32.50", "PIX", "DINHEIRO", null),
                "canal", MensagensLancamento.CANAL_INVALIDO);
    }

    @Test
    void recusaFormaDePagamentoAusente() {
        assertRecusaCampo(venda("VENDA", "32.50", "WHATSAPP_BALCAO", null, null),
                "formaPagamento", MensagensLancamento.FORMA_PAGAMENTO_OBRIGATORIA);
    }

    @Test
    void recusaFormaDePagamentoForaDaLista() {
        assertRecusaCampo(venda("VENDA", "32.50", "WHATSAPP_BALCAO", "BOLETO", null),
                "formaPagamento", MensagensLancamento.FORMA_PAGAMENTO_INVALIDA);
    }

    @Test
    void recusaDescricaoAcimaDeOitentaCaracteres() {
        assertRecusaCampo(venda("VENDA", "32.50", "WHATSAPP_BALCAO", "DINHEIRO",
                        "a".repeat(81)),
                "descricao", MensagensLancamento.DESCRICAO_LONGA);
    }

    @Test
    void recusaDiaInexistente() {
        var resposta = registrarComErro(999999L, vendaValida());

        assertEquals(404, resposta.getStatusCode().value());
        Map corpo = resposta.getBody();
        assertNotNull(corpo);
        assertEquals("Dia não encontrado.", corpo.get("mensagem"));
        assertEquals(List.of("Dia não encontrado."), corpo.get("erros"));
        assertEquals(false, corpo.get("sucesso"));
    }

    @Test
    void recusaDiaIdEmFormatoInvalido() {
        var resposta = registrarComErro("abc", vendaValida());

        assertEquals(404, resposta.getStatusCode().value());
        Map corpo = resposta.getBody();
        assertNotNull(corpo);
        assertEquals("Dia não encontrado.", corpo.get("mensagem"));
    }

    @Test
    void corpoInvalidoComDiaInexistenteRespondeQuatrocentos() {
        var resposta = registrarComErro(999999L, new LinkedHashMap<>());

        assertEquals(400, resposta.getStatusCode().value());
        Map corpo = resposta.getBody();
        assertNotNull(corpo);
        assertEquals("[tipo] " + MensagensLancamento.TIPO_INVALIDO, corpo.get("message"));
    }

    @Test
    void corpoAusenteRespondeQuatrocentos() {
        DiaDTO dia = criarDiaAtual();

        var resposta = registrarSemCorpo(dia.getId());

        assertEquals(400, resposta.getStatusCode().value());
        Map corpo = resposta.getBody();
        assertNotNull(corpo);
        assertEquals("[tipo] " + MensagensLancamento.TIPO_INVALIDO, corpo.get("message"));
        assertEquals(0L, contarLancamentos(dia.getId()));
    }

    private void assertRecusaCampo(Map<String, Object> corpo, String campo, String mensagem) {
        DiaDTO dia = criarDiaAtual();

        var resposta = registrarComErro(dia.getId(), corpo);

        assertEquals(400, resposta.getStatusCode().value(), campo);
        Map erro = resposta.getBody();
        assertNotNull(erro, campo);
        assertEquals("[" + campo + "] " + mensagem, erro.get("message"), campo);
        assertEquals("WARNING", erro.get("severity"), campo);
        assertEquals(400, erro.get("status"), campo);
        assertEquals(0L, contarLancamentos(dia.getId()), campo);
    }
}
