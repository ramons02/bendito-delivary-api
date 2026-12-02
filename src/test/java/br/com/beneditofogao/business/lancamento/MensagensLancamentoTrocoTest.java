package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MensagensLancamentoTrocoTest {

    @Test
    void asMensagensDoValorRecebidoCoincidemComOContrato() {
        assertEquals("[valorRecebido] Informe quanto o cliente entregou, em reais.",
                comCampo(MensagensLancamento.VALOR_RECEBIDO_OBRIGATORIO));
        assertEquals("[valorRecebido] O valor recebido só vale para pagamento em dinheiro.",
                comCampo(MensagensLancamento.VALOR_RECEBIDO_SO_EM_DINHEIRO));
        assertEquals("[valorRecebido] Informe um valor recebido válido, em reais.",
                comCampo(MensagensLancamento.VALOR_RECEBIDO_INVALIDO));
        assertEquals("[valorRecebido] Use no máximo duas casas decimais.",
                comCampo(MensagensLancamento.VALOR_RECEBIDO_CASAS_DECIMAIS));
        assertEquals("[valorRecebido] O valor recebido deve ser de no máximo R$ 99.999,99.",
                comCampo(MensagensLancamento.VALOR_RECEBIDO_ACIMA_DO_LIMITE));
        assertEquals("[valorRecebido] O valor recebido é menor que o valor da venda.",
                comCampo(MensagensLancamento.VALOR_RECEBIDO_MENOR_QUE_VENDA));
    }

    private String comCampo(String mensagem) {
        return "[valorRecebido] " + mensagem;
    }
}
