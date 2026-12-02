package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.core.exceptions.BusinessException;
import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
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

    @Test
    void interpretaOIdentificadorRecebidoComoTextoDecimal() {
        assertEquals(17L, validation.interpretarDiaId("17"));
        assertEquals(17L, validation.interpretarDiaId("017"));
        assertEquals(17L, validation.interpretarDiaId(" 17 "));
    }

    @Test
    void recusaIdentificadorAusenteComCampoObrigatorio() {
        for (String valor : new String[] {null, "", "   "}) {
            var ex = assertThrows(FieldValidationException.class,
                    () -> validation.interpretarDiaId(valor));
            assertEquals("diaId", ex.getField());
            assertEquals(DiaMensagens.DIA_ID_OBRIGATORIO, ex.getMessage());
        }
    }

    @Test
    void recusaIdentificadorQueNaoENumeroComoDiaNaoEncontrado() {
        for (String valor : new String[] {"abc", "17a", "99999999999999999999"}) {
            var ex = assertThrows(EntidadeNaoEncontradaException.class,
                    () -> validation.interpretarDiaId(valor));
            assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, ex.getMessage());
        }
    }

    @Test
    void aceitaEncerramentoDoDiaEmAndamentoInformado() {
        DiaModel dia = diaValido();
        dia.setId(17L);
        assertDoesNotThrow(() -> validation.validarEncerramento(dia, dia));
    }

    @Test
    void recusaEncerramentoQuandoODiaInformadoNaoEODiaEmAndamento() {
        DiaModel antigo = diaValido();
        antigo.setId(17L);
        DiaModel novo = diaValido();
        novo.setId(18L);

        var ex = assertThrows(BusinessException.class,
                () -> validation.validarEncerramento(antigo, novo));

        assertEquals(DiaMensagens.DIA_JA_ENCERRADO, ex.getMessage());
    }

    @Test
    void recusaEncerramentoDeDiaJaEncerrado() {
        DiaModel encerrado = diaValido();
        encerrado.setId(17L);
        encerrado.setEstado(EstadoDia.ENCERRADO);
        DiaModel emAndamento = diaValido();
        emAndamento.setId(18L);

        var ex = assertThrows(BusinessException.class,
                () -> validation.validarEncerramento(encerrado, emAndamento));

        assertEquals(DiaMensagens.DIA_JA_ENCERRADO, ex.getMessage());
    }

    @Test
    void recusaEncerramentoDeDiaSemMovimentacoes() {
        var ex = assertThrows(BusinessException.class,
                () -> validation.validarTemMovimentacoes(false));

        assertEquals(DiaMensagens.DIA_SEM_MOVIMENTACOES, ex.getMessage());
    }

    @Test
    void aceitaEncerramentoDeDiaComMovimentacoes() {
        assertDoesNotThrow(() -> validation.validarTemMovimentacoes(true));
    }

    @Test
    void aceitaEncerramentoDeDiaSoComMovimentacoesEstornadas() {
        // A movimentação estornada continua no dia: a leitura de existência conta
        // todas, e a validação recebe verdadeiro.
        assertDoesNotThrow(() -> validation.validarTemMovimentacoes(true));
    }

    @Test
    void recusaEscritaEmDiaEncerrado() {
        DiaModel encerrado = diaValido();
        encerrado.setId(17L);
        encerrado.setEstado(EstadoDia.ENCERRADO);

        var ex = assertThrows(BusinessException.class,
                () -> validation.validarDiaAceitaEscrita(encerrado, null));

        assertEquals(DiaMensagens.DIA_ENCERRADO, ex.getMessage());
    }

    @Test
    void recusaEscritaEmDiaQueNaoEOMaisEmAndamento() {
        DiaModel antigo = diaValido();
        antigo.setId(17L);
        DiaModel novo = diaValido();
        novo.setId(18L);

        var ex = assertThrows(BusinessException.class,
                () -> validation.validarDiaAceitaEscrita(antigo, novo));

        assertEquals(DiaMensagens.DIA_ENCERRADO, ex.getMessage());
    }

    @Test
    void aceitaEscritaNoDiaEmAndamentoAtual() {
        DiaModel atual = diaValido();
        atual.setId(18L);
        assertDoesNotThrow(() -> validation.validarDiaAceitaEscrita(atual, atual));
    }

    @Test
    void asMensagensFixasSaoAsDoContrato() {
        assertEquals("Dia não encontrado.", DiaMensagens.DIA_NAO_ENCONTRADO);
        assertEquals("Não há dia em andamento para encerrar.", DiaMensagens.SEM_DIA_EM_ANDAMENTO);
        assertEquals("Informe o dia que está sendo encerrado.", DiaMensagens.DIA_ID_OBRIGATORIO);
        assertEquals("Este dia não tem movimentações e não pode ser encerrado.",
                DiaMensagens.DIA_SEM_MOVIMENTACOES);
        assertEquals("Este dia já foi encerrado. A tela foi atualizada para o dia em andamento.",
                DiaMensagens.DIA_JA_ENCERRADO);
        assertEquals("Este dia está encerrado e não aceita lançamentos. A tela foi atualizada para o dia em andamento.",
                DiaMensagens.DIA_ENCERRADO);
    }

    private DiaModel diaValido() {
        DiaModel dia = new DiaModel();
        dia.setDataInicio(LocalDate.of(2026, 12, 2));
        dia.setHoraInicio(LocalTime.of(8, 15));
        dia.setEstado(EstadoDia.EM_ANDAMENTO);
        return dia;
    }
}
