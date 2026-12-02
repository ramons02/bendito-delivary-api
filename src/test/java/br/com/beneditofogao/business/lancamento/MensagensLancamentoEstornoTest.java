package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MensagensLancamentoEstornoTest {

    @Test
    void asMensagensDoEstornoSaoAsDoContrato() {
        assertEquals("Movimentação não encontrada.", MensagensLancamento.MOVIMENTACAO_NAO_ENCONTRADA);
        assertEquals("Esta movimentação já foi estornada.", MensagensLancamento.MOVIMENTACAO_JA_ESTORNADA);
    }

    @Test
    void aExcecaoDeMovimentacaoNaoEncontradaUsaAMensagemFixa() {
        assertEquals("Movimentação não encontrada.", new LancamentoNaoEncontradoException().getMessage());
    }
}
