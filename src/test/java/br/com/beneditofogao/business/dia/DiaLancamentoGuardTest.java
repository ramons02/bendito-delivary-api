package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.core.exceptions.BusinessException;
import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DiaLancamentoGuardTest {

    @Mock IDiaRepository repository;

    DiaLancamentoGuard guard;

    @BeforeEach
    void preparar() {
        guard = new DiaLancamentoGuard(repository, new DiaValidation());
    }

    @Test
    void aceitaEscritaNoDiaEmAndamentoAtual() {
        DiaModel atual = dia(17L, EstadoDia.EM_ANDAMENTO);
        when(repository.buscarPorId(17L)).thenReturn(Optional.of(atual));
        when(repository.buscarEmAndamentoParaAtualizacao()).thenReturn(Optional.of(atual));

        DiaModel retorno = guard.validar("17");

        assertEquals(17L, retorno.getId());
    }

    @Test
    void recusaEscritaEmDiaEncerrado() {
        DiaModel encerrado = dia(17L, EstadoDia.ENCERRADO);
        DiaModel atual = dia(18L, EstadoDia.EM_ANDAMENTO);
        when(repository.buscarPorId(17L)).thenReturn(Optional.of(encerrado));
        when(repository.buscarEmAndamentoParaAtualizacao()).thenReturn(Optional.of(atual));

        var ex = assertThrows(BusinessException.class, () -> guard.validar("17"));

        assertEquals(DiaMensagens.DIA_ENCERRADO, ex.getMessage());
    }

    @Test
    void recusaEstornoEmDiaEncerrado() {
        // O estorno passa pela mesma guarda, com o identificador já conferido.
        DiaModel encerrado = dia(17L, EstadoDia.ENCERRADO);
        DiaModel atual = dia(18L, EstadoDia.EM_ANDAMENTO);
        when(repository.buscarPorId(17L)).thenReturn(Optional.of(encerrado));
        when(repository.buscarEmAndamentoParaAtualizacao()).thenReturn(Optional.of(atual));

        var ex = assertThrows(BusinessException.class, () -> guard.validar(Long.valueOf(17L).toString()));

        assertEquals(DiaMensagens.DIA_ENCERRADO, ex.getMessage());
    }

    @Test
    void recusaEscritaEmDiaQueNaoEOMaisEmAndamento() {
        DiaModel antigo = dia(17L, EstadoDia.EM_ANDAMENTO);
        DiaModel atual = dia(18L, EstadoDia.EM_ANDAMENTO);
        when(repository.buscarPorId(17L)).thenReturn(Optional.of(antigo));
        when(repository.buscarEmAndamentoParaAtualizacao()).thenReturn(Optional.of(atual));

        var ex = assertThrows(BusinessException.class, () -> guard.validar("17"));

        assertEquals(DiaMensagens.DIA_ENCERRADO, ex.getMessage());
    }

    @Test
    void recusaDiaInexistenteComMensagemFixa() {
        when(repository.buscarPorId(999L)).thenReturn(Optional.empty());

        var ex = assertThrows(EntidadeNaoEncontradaException.class, () -> guard.validar("999"));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, ex.getMessage());
    }

    @Test
    void recusaIdentificadorInvalidoComDiaNaoEncontrado() {
        var ex = assertThrows(EntidadeNaoEncontradaException.class, () -> guard.validar("abc"));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, ex.getMessage());
    }

    private DiaModel dia(Long id, EstadoDia estado) {
        DiaModel dia = new DiaModel();
        dia.setId(id);
        dia.setDataInicio(LocalDate.of(2026, 12, 2));
        dia.setHoraInicio(LocalTime.of(8, 0));
        dia.setEstado(estado);
        dia.setAtivo(true);
        return dia;
    }
}
