package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LancamentoTrocoTotaisIT extends LancamentoIntegrationTestBase {

    @Test
    void osTotaisSomamSoOValorDaVendaENuncaORecebidoNemOTroco() {
        DiaDTO dia = criarDiaAtual();
        Map<String, Object> dinheiro = vendaValida();
        dinheiro.put("valorRecebido", "50.00");
        registrar(dia.getId(), dinheiro);
        registrar(dia.getId(), venda("VENDA", "20.00", "IFOOD", "PIX", null));

        DiaDTO depois = restTemplate.getForEntity(url(ATUAL), DiaDTO.class).getBody();

        assertNotNull(depois);
        assertEquals("52.50", depois.getTotalEntradas());
        assertEquals("52.50", depois.getResultado());

        // Dinheiro em gaveta: soma do valor das vendas em dinheiro, sem recebido nem troco.
        assertEquals("32.50", jdbc.queryForObject("""
                SELECT COALESCE(SUM(valor), 0)::text FROM lancamento
                 WHERE dia_id = ? AND forma_pagamento = 'DINHEIRO'
                """, String.class, dia.getId()));
    }

    @Test
    void dinheiroEAsDemaisFormasContinuamGruposDisjuntos() {
        DiaDTO dia = criarDiaAtual();
        Map<String, Object> dinheiro = vendaValida();
        dinheiro.put("valorRecebido", "40.00");
        registrar(dia.getId(), dinheiro);
        registrar(dia.getId(), venda("VENDA", "10.00", "IFOOD", "CARTAO_DEBITO", null));

        long emDinheiro = jdbc.queryForObject(
                "SELECT COUNT(*) FROM lancamento WHERE dia_id = ? AND forma_pagamento = 'DINHEIRO'",
                Long.class, dia.getId());
        long outras = jdbc.queryForObject(
                "SELECT COUNT(*) FROM lancamento WHERE dia_id = ? AND forma_pagamento <> 'DINHEIRO'",
                Long.class, dia.getId());

        assertEquals(1L, emDinheiro);
        assertEquals(1L, outras);
    }
}
