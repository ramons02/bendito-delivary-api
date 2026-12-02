package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.com.beneditofogao.core.exceptions.BusinessException;
import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class DiaLancamentoGuardIT extends DiaIntegrationTestBase {

    @Autowired
    DiaLancamentoGuard guard;

    @Test
    void recusaEscritaNoDiaEncerradoESemGravarNada() {
        DiaDTO diaA = criarDiaAtual();
        lancar(diaA.getId(), "VENDA", "30.00");
        DiaDTO diaB = encerrar(diaA.getId().toString()).getBody().diaEmAndamento();

        var ex = assertThrows(BusinessException.class,
                () -> guard.validar(diaA.getId().toString()));

        assertEquals(DiaMensagens.DIA_ENCERRADO, ex.getMessage());
        assertEquals(1L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM lancamento WHERE dia_id = ?", Long.class, diaA.getId()));
        assertEquals(0L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM lancamento WHERE dia_id = ?", Long.class, diaB.getId()));
    }

    @Test
    void aceitaEscritaNoDiaEmAndamentoAtual() {
        DiaDTO dia = criarDiaAtual();

        DiaModel retorno = guard.validar(dia.getId().toString());

        assertEquals(dia.getId(), retorno.getId());
        assertEquals(EstadoDia.EM_ANDAMENTO, retorno.getEstado());
    }

    @Test
    void recusaDiaInexistenteComMensagemFixa() {
        criarDiaAtual();

        var ex = assertThrows(EntidadeNaoEncontradaException.class,
                () -> guard.validar("999"));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, ex.getMessage());
    }

    @Test
    void recusaIdentificadorInvalidoComDiaNaoEncontrado() {
        criarDiaAtual();

        var ex = assertThrows(EntidadeNaoEncontradaException.class,
                () -> guard.validar("abc"));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, ex.getMessage());
    }
}
