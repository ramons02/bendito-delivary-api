package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class DiaApiIT extends AbstractIntegrationTest {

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
    void primeiroAcessoCriaODiaEmAndamentoSemAbertura() {
        var resp = restTemplate.getForEntity(url(BASE), DiaDTO.class);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        DiaDTO dia = resp.getBody();
        assertNotNull(dia);
        assertNotNull(dia.getId());
        assertEquals(LocalDate.now(FUSO).toString(), dia.getDataInicio());
        assertNotNull(dia.getHoraInicio());
        assertEquals("EM_ANDAMENTO", dia.getEstado());
        assertEquals(0L, dia.getTotalLancamentos());
        assertFalse(dia.isIniciadoEmDataAnterior());
    }

    @Test
    void chamadasRepetidasDevolvemOMesmoDia() {
        DiaDTO primeiro = restTemplate.getForEntity(url(BASE), DiaDTO.class).getBody();
        DiaDTO segundo = restTemplate.getForEntity(url(BASE), DiaDTO.class).getBody();

        assertNotNull(primeiro);
        assertNotNull(segundo);
        assertEquals(primeiro.getId(), segundo.getId());
        assertEquals(primeiro.getDataInicio(), segundo.getDataInicio());
        assertEquals(primeiro.getHoraInicio(), segundo.getHoraInicio());
    }

    private void limparTabelas() {
        jdbc.execute("DELETE FROM lancamento");
        jdbc.execute("DELETE FROM dia");
    }
}
