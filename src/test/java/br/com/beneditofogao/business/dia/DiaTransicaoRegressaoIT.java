package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class DiaTransicaoRegressaoIT extends DiaIntegrationTestBase {

    @Test
    void falhaAoInserirODiaNovoDesfazOEncerramentoInteiro() {
        DiaDTO dia = criarDiaAtual();
        lancar(dia.getId(), "VENDA", "80.00");
        criarFalhaNaInsercaoDoDia();

        try {
            var resposta = encerrarComErro(dia.getId().toString());

            assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, resposta.getStatusCode());
            assertNotNull(resposta.getBody());
            assertEquals("Erro interno. Tente novamente em instantes.",
                    resposta.getBody().get("mensagem"));
        } finally {
            removerFalhaNaInsercaoDoDia();
        }

        assertEquals("EM_ANDAMENTO", estadoDoDia(dia.getId()));
        assertNull(encerradoEmDoDia(dia.getId()));
        assertEquals(1L, contarDias());
        assertEquals(1L, contarDiasEmAndamento());
        assertEquals(1L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM lancamento WHERE dia_id = ?", Long.class, dia.getId()));

        var depois = encerrar(dia.getId().toString());
        assertEquals(HttpStatus.OK, depois.getStatusCode());
        assertEquals("ENCERRADO", estadoDoDia(dia.getId()));
        assertEquals(2L, contarDias());
    }

    private void criarFalhaNaInsercaoDoDia() {
        jdbc.execute("""
                CREATE OR REPLACE FUNCTION falha_novo_dia() RETURNS trigger AS $$
                BEGIN
                    RAISE EXCEPTION 'falha simulada na criacao do novo dia';
                END;
                $$ LANGUAGE plpgsql
                """);
        jdbc.execute("DROP TRIGGER IF EXISTS trg_falha_novo_dia ON dia");
        jdbc.execute("""
                CREATE TRIGGER trg_falha_novo_dia
                BEFORE INSERT ON dia
                FOR EACH ROW EXECUTE FUNCTION falha_novo_dia()
                """);
    }

    private void removerFalhaNaInsercaoDoDia() {
        jdbc.execute("DROP TRIGGER IF EXISTS trg_falha_novo_dia ON dia");
        jdbc.execute("DROP FUNCTION IF EXISTS falha_novo_dia()");
    }
}
