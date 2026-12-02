package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import br.com.beneditofogao.business.dia.DiaDTO;
import org.junit.jupiter.api.Test;

class LancamentoSaidaDiaEncerradoRegressaoIT extends LancamentoIntegrationTestBase {

    @Test
    void saidaComODiaAntigoERecusadaDepoisDoFechamentoENadaMudaNoDiaEncerrado() {
        DiaDTO dia = criarDiaAtual();
        assertEquals(201, registrar(dia.getId(), saidaValida()).getStatusCode().value());

        var encerramento = encerrar(dia.getId());
        assertEquals(200, encerramento.getStatusCode().value());
        assertNotNull(encerramento.getBody());
        Long novoDiaId = encerramento.getBody().diaEmAndamento().getId();

        var recusa = registrarComErro(dia.getId(), saidaValida());

        assertEquals(422, recusa.getStatusCode().value());
        assertNotNull(recusa.getBody());
        assertEquals(MensagensLancamento.DIA_ENCERRADO, recusa.getBody().get("mensagem"));
        assertEquals(1L, contarLancamentos(dia.getId()));
        assertEquals(0L, contarLancamentos(novoDiaId));

        DiaDTO encerrado = historico().getBody().itens().get(0);
        assertEquals(dia.getId(), encerrado.getId());
        assertEquals(1L, encerrado.getTotalLancamentos());
        assertEquals("60.00", encerrado.getTotalDespesas());
        assertEquals("-60.00", encerrado.getResultado());
    }
}
