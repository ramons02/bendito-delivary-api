package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DiaPersistenciaIT extends AbstractIntegrationTest {

    private static final String BASE = "/api/v1/dias/atual";

    @BeforeEach
    void limparAntes() {
        limparTabelas();
    }

    @AfterEach
    void limparDepois() {
        limparTabelas();
    }

    @Test
    void lancamentoContinuaAssociadoAoDiaDepoisDeNovaLeitura() {
        DiaDTO dia = restTemplate.getForEntity(url(BASE), DiaDTO.class).getBody();
        assertNotNull(dia);

        jdbc.update("""
                INSERT INTO lancamento
                    (dia_id, tipo, valor, canal, forma_pagamento, origem,
                     registrado_em, data_hora_criacao, valor_recebido, troco, ativo)
                VALUES (?, 'VENDA', 12.50, 'WHATSAPP_BALCAO', 'DINHEIRO', 'MANUAL',
                        now(), now(), 12.50, 0, true)
                """, dia.getId());

        DiaDTO depois = restTemplate.getForEntity(url(BASE), DiaDTO.class).getBody();

        assertNotNull(depois);
        assertEquals(dia.getId(), depois.getId());
        assertEquals(1L, depois.getTotalLancamentos());
        assertEquals(Long.valueOf(1L), jdbc.queryForObject(
                "SELECT COUNT(*) FROM lancamento WHERE dia_id = ?", Long.class, dia.getId()));
    }

    private void limparTabelas() {
        jdbc.execute("DELETE FROM lancamento");
        jdbc.execute("DELETE FROM dia");
    }
}
