package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.core.exceptions.NegocioException;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class DiaValidationTest {

    private final DiaValidation validation = new DiaValidation();

    @Test
    void naoLancaExcecaoQuandoDiaValido() {
        assertDoesNotThrow(() -> validation.validar(diaValido()));
    }

    @Test
    void lancaExcecaoQuandoDataDeInicioEstaAusente() {
        DiaModel dia = diaValido();
        dia.setDataInicio(null);
        var ex = assertThrows(NegocioException.class, () -> validation.validar(dia));
        assertTrue(ex.getMessage().contains("Data de início"));
    }

    @Test
    void lancaExcecaoQuandoHoraDeInicioEstaAusente() {
        DiaModel dia = diaValido();
        dia.setHoraInicio(null);
        var ex = assertThrows(NegocioException.class, () -> validation.validar(dia));
        assertTrue(ex.getMessage().contains("Hora de início"));
    }

    @Test
    void lancaExcecaoQuandoEstadoEstaAusente() {
        DiaModel dia = diaValido();
        dia.setEstado(null);
        var ex = assertThrows(NegocioException.class, () -> validation.validar(dia));
        assertTrue(ex.getMessage().contains("Estado do dia"));
    }

    private DiaModel diaValido() {
        DiaModel dia = new DiaModel();
        dia.setDataInicio(LocalDate.of(2026, 12, 2));
        dia.setHoraInicio(LocalTime.of(8, 15));
        dia.setEstado(EstadoDia.EM_ANDAMENTO);
        return dia;
    }
}
