package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import br.com.beneditofogao.business.dia.DiaDTO;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class LancamentoClassificacaoIT extends LancamentoIntegrationTestBase {

    @Test
    void cadaFormaDePagamentoFicaGuardadaEGrupoDinheiroEDigitalSaoDisjuntos() {
        DiaDTO dia = criarDiaAtual();

        for (FormaPagamento forma : FormaPagamento.values()) {
            var corpo = vendaValida();
            corpo.put("formaPagamento", forma.name());
            if (forma != FormaPagamento.DINHEIRO) {
                corpo.remove("valorRecebido");
            }

            var resposta = registrar(dia.getId(), corpo);

            assertEquals(HttpStatus.CREATED, resposta.getStatusCode(), forma.name());
            assertNotNull(resposta.getBody(), forma.name());
            assertEquals(forma.name(), resposta.getBody().getFormaPagamento(), forma.name());
            assertFalse(resposta.getBody().isEstornado(), forma.name());
            assertNull(resposta.getBody().getEstornadoEm(), forma.name());
        }

        long emDinheiro = jdbc.queryForObject("""
                SELECT COUNT(*) FROM lancamento
                 WHERE dia_id = ? AND forma_pagamento = 'DINHEIRO'
                """, Long.class, dia.getId());
        long digitais = jdbc.queryForObject("""
                SELECT COUNT(*) FROM lancamento
                 WHERE dia_id = ? AND forma_pagamento <> 'DINHEIRO'
                """, Long.class, dia.getId());

        assertEquals(1L, emDinheiro);
        assertEquals(5L, digitais);
        assertEquals(FormaPagamento.values().length, emDinheiro + digitais);
    }
}
