package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Regressão da migration V5: vendas em dinheiro gravadas antes da calculadora de
 * troco recebem o valor recebido igual ao valor e troco zero, sem mudar os totais.
 * Roda num esquema próprio, migrado até a V4, para simular o banco antigo.
 */
class LancamentoTrocoRegressaoIT extends LancamentoIntegrationTestBase {

    private static final String ESQUEMA = "regressao_v5";

    @AfterEach
    void removerEsquema() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + ESQUEMA + " CASCADE");
    }

    @Test
    void vendasEmDinheiroAnterioresGanhamRecebidoIgualAoValorETrocoZero() {
        DataSource fonte = jdbc.getDataSource();
        jdbc.execute("DROP SCHEMA IF EXISTS " + ESQUEMA + " CASCADE");
        Flyway.configure().dataSource(fonte).schemas(ESQUEMA).target("4").load().migrate();

        Long diaId = jdbc.queryForObject("""
                INSERT INTO regressao_v5.dia (data_inicio, hora_inicio, estado)
                VALUES (DATE '2026-12-01', TIME '08:00', 'EM_ANDAMENTO') RETURNING id
                """, Long.class);
        jdbc.update("""
                INSERT INTO regressao_v5.lancamento
                    (dia_id, tipo, valor, canal, forma_pagamento, origem, registrado_em)
                VALUES (?, 'VENDA', 32.50, 'WHATSAPP_BALCAO', 'DINHEIRO', 'MANUAL', now()),
                       (?, 'VENDA', 20.00, 'IFOOD', 'PIX', 'MANUAL', now())
                """, diaId, diaId);
        String totalAntes = total(diaId);

        Flyway.configure().dataSource(fonte).schemas(ESQUEMA).load().migrate();

        Map<String, Object> dinheiro = jdbc.queryForMap("""
                SELECT valor_recebido::text AS recebido, troco::text AS troco
                  FROM regressao_v5.lancamento WHERE forma_pagamento = 'DINHEIRO'
                """);
        assertEquals("32.50", dinheiro.get("recebido"));
        assertEquals("0.00", dinheiro.get("troco"));

        Map<String, Object> pix = jdbc.queryForMap("""
                SELECT valor_recebido, troco FROM regressao_v5.lancamento WHERE forma_pagamento = 'PIX'
                """);
        assertEquals(null, pix.get("valor_recebido"));
        assertEquals(null, pix.get("troco"));
        assertEquals(totalAntes, total(diaId));
    }

    private String total(Long diaId) {
        return jdbc.queryForObject(
                "SELECT SUM(valor)::text FROM regressao_v5.lancamento WHERE dia_id = ?", String.class, diaId);
    }
}
