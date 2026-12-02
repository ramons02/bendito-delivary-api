package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.com.beneditofogao.business.dia.DiaMensagens;
import org.junit.jupiter.api.Test;

class MensagensLancamentoTest {

    @Test
    void asMensagensDeCampoCoincidemComOContrato() {
        assertEquals("Informe o tipo do lançamento.", MensagensLancamento.TIPO_INVALIDO);
        assertEquals("Informe um valor válido, em reais.", MensagensLancamento.VALOR_INVALIDO);
        assertEquals("Informe um valor maior que zero.", MensagensLancamento.VALOR_MAIOR_QUE_ZERO);
        assertEquals("O valor da venda deve ser de no máximo R$ 99.999,99.",
                MensagensLancamento.VALOR_ACIMA_DO_LIMITE);
        assertEquals("Use no máximo duas casas decimais.", MensagensLancamento.VALOR_CASAS_DECIMAIS);
        assertEquals("Escolha o canal de venda.", MensagensLancamento.CANAL_OBRIGATORIO);
        assertEquals("Canal de venda inválido.", MensagensLancamento.CANAL_INVALIDO);
        assertEquals("Escolha a forma de pagamento.", MensagensLancamento.FORMA_PAGAMENTO_OBRIGATORIA);
        assertEquals("Forma de pagamento inválida.", MensagensLancamento.FORMA_PAGAMENTO_INVALIDA);
        assertEquals("A descrição deve ter no máximo 80 caracteres.",
                MensagensLancamento.DESCRICAO_LONGA);
    }

    @Test
    void asRecusasDeDiaSaoAsMesmasDaGuardaDaTransicao() {
        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, MensagensLancamento.DIA_NAO_ENCONTRADO);
        assertEquals(DiaMensagens.DIA_ENCERRADO, MensagensLancamento.DIA_ENCERRADO);
        assertEquals("Dia não encontrado.", MensagensLancamento.DIA_NAO_ENCONTRADO);
        assertEquals("Este dia está encerrado e não aceita lançamentos. "
                + "A tela foi atualizada para o dia em andamento.", MensagensLancamento.DIA_ENCERRADO);
    }
}
