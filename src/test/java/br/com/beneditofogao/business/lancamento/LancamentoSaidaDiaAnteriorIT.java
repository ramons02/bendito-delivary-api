package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.dia.DiaDTO;
import java.sql.Date;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class LancamentoSaidaDiaAnteriorIT extends LancamentoIntegrationTestBase {

    @Test
    void aceitaSaidaEmDiaIniciadoEmDataAnterior() {
        DiaDTO dia = criarDiaAtual();
        LocalDate ontem = LocalDate.now(ZoneId.of("America/Sao_Paulo")).minusDays(1);
        jdbc.update("UPDATE dia SET data_inicio = ?, hora_inicio = '23:00:00' WHERE id = ?",
                Date.valueOf(ontem), dia.getId());

        var resposta = registrar(dia.getId(), saidaValida());

        assertEquals(201, resposta.getStatusCode().value());
        DiaDTO atual = criarDiaAtual();
        assertTrue(atual.isIniciadoEmDataAnterior());
        assertEquals(1L, atual.getTotalLancamentos());
        assertEquals("60.00", atual.getTotalDespesas());
    }
}
