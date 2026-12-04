package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;

import br.com.beneditofogao.business.lancamento.MensagensLancamento;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** Confere, texto a texto, as mensagens do pedido contra as tabelas do contrato. */
class MensagensPedidoTest {

    @Test
    void asMensagensNovasDeCampoCoincidemComOContrato() {
        assertEquals("[cliente] Informe o nome do cliente.",
                "[cliente] " + MensagensPedido.CLIENTE_OBRIGATORIO);
        assertEquals("[cliente] O nome do cliente deve ter no máximo 60 caracteres.",
                "[cliente] " + MensagensPedido.CLIENTE_LONGO);
        assertEquals("[telefone] Informe o telefone com DDD, 10 ou 11 números.",
                "[telefone] " + MensagensPedido.TELEFONE_INVALIDO);
        assertEquals("[itens] Adicione ao menos um item ao pedido.",
                "[itens] " + MensagensPedido.ITENS_OBRIGATORIOS);
        assertEquals("[itens] Item do cardápio inválido.",
                "[itens] " + MensagensPedido.ITEM_INVALIDO);
        assertEquals("[itens] A quantidade de cada item deve ser um número inteiro de 1 a 999.",
                "[itens] " + MensagensPedido.QUANTIDADE_INVALIDA);
        assertEquals("[itens] O mesmo item aparece mais de uma vez no pedido.",
                "[itens] " + MensagensPedido.ITEM_REPETIDO);
        assertEquals("[itens] Um item escolhido não está mais disponível no cardápio.",
                "[itens] " + MensagensPedido.ITEM_INDISPONIVEL);
        assertEquals("[total] Informe o total do pedido.",
                "[total] " + MensagensPedido.TOTAL_INVALIDO);
        assertEquals("[total] O total do pedido deve ser de no máximo R$ 99.999,99.",
                "[total] " + MensagensPedido.TOTAL_ACIMA_DO_LIMITE);
        assertEquals("[valorRecebido] O valor recebido é menor que o total do pedido.",
                "[valorRecebido] " + MensagensPedido.VALOR_RECEBIDO_MENOR_QUE_TOTAL);
        assertEquals("[observacao] A observação deve ter no máximo 100 caracteres.",
                "[observacao] " + MensagensPedido.OBSERVACAO_LONGA);
    }

    @Test
    void aRecusaDePrecoAlteradoCoincideComOContrato() {
        assertEquals("O preço de algum item mudou. Confira o total e registre de novo.",
                MensagensPedido.PRECO_ALTERADO);
    }

    @Test
    void aRecusaDePedidoNaoEncontradoCoincideComOContrato() {
        assertEquals("Pedido não encontrado.", MensagensPedido.PEDIDO_NAO_ENCONTRADO);
    }

    @Test
    void aRecusaDePedidoJaCanceladoCoincideComOContrato() {
        assertEquals("Este pedido já foi cancelado.", MensagensPedido.PEDIDO_JA_CANCELADO);
    }

    @Test
    void saoQuinzeConstantes() {
        long constantes = Arrays.stream(MensagensPedido.class.getDeclaredFields())
                .map(Field::getModifiers)
                .filter(m -> Modifier.isStatic(m) && Modifier.isFinal(m) && Modifier.isPublic(m))
                .count();
        assertEquals(15, constantes);
    }

    @Test
    void asNoveMensagensReaproveitadasDoLancamentoCoincidemComOContrato() {
        assertEquals("[canal] Escolha o canal de venda.", "[canal] " + MensagensLancamento.CANAL_OBRIGATORIO);
        assertEquals("[canal] Canal de venda inválido.", "[canal] " + MensagensLancamento.CANAL_INVALIDO);
        assertEquals("[formaPagamento] Escolha a forma de pagamento.",
                "[formaPagamento] " + MensagensLancamento.FORMA_PAGAMENTO_OBRIGATORIA);
        assertEquals("[formaPagamento] Forma de pagamento inválida.",
                "[formaPagamento] " + MensagensLancamento.FORMA_PAGAMENTO_INVALIDA);
        assertEquals("[valorRecebido] Informe quanto o cliente entregou, em reais.",
                "[valorRecebido] " + MensagensLancamento.VALOR_RECEBIDO_OBRIGATORIO);
        assertEquals("[valorRecebido] O valor recebido só vale para pagamento em dinheiro.",
                "[valorRecebido] " + MensagensLancamento.VALOR_RECEBIDO_SO_EM_DINHEIRO);
        assertEquals("[valorRecebido] Informe um valor recebido válido, em reais.",
                "[valorRecebido] " + MensagensLancamento.VALOR_RECEBIDO_INVALIDO);
        assertEquals("[valorRecebido] Use no máximo duas casas decimais.",
                "[valorRecebido] " + MensagensLancamento.VALOR_RECEBIDO_CASAS_DECIMAIS);
        assertEquals("[valorRecebido] O valor recebido deve ser de no máximo R$ 99.999,99.",
                "[valorRecebido] " + MensagensLancamento.VALOR_RECEBIDO_ACIMA_DO_LIMITE);
    }
}
