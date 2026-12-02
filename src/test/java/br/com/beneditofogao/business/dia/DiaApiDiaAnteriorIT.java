package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DiaApiDiaAnteriorIT extends AbstractIntegrationTest {

    private static final String BASE = "/api/v1/dias/atual";
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    @BeforeEach
    void limparAntes() {
        limparTabelas();
    }

    @AfterEach
    void limparDepois() {
        limparTabelas();
    }

    @Test
    void diaIniciadoOntemVemMarcadoComADataDeInicioReal() {
        LocalDate ontem = LocalDate.now(FUSO).minusDays(1);
        jdbc.update("""
                INSERT INTO dia (data_inicio, hora_inicio, estado, data_hora_criacao, ativo)
                VALUES (?, '08:00:00', 'EM_ANDAMENTO', now(), true)
                """, ontem);

        DiaDTO dia = restTemplate.getForEntity(url(BASE), DiaDTO.class).getBody();

        assertNotNull(dia);
        assertTrue(dia.isIniciadoEmDataAnterior());
        assertEquals(ontem.toString(), dia.getDataInicio());
        assertEquals("08:00:00", dia.getHoraInicio());
    }

    private void limparTabelas() {
        jdbc.execute("DELETE FROM lancamento");
        jdbc.execute("DELETE FROM dia");
    }
}
