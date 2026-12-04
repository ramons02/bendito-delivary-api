package br.com.beneditofogao.business.pedido;

import br.com.beneditofogao.business.dia.IdRotaFormato;
import br.com.beneditofogao.business.lancamento.CanalVenda;
import br.com.beneditofogao.business.lancamento.FormaPagamento;
import br.com.beneditofogao.business.lancamento.MensagensLancamento;
import br.com.beneditofogao.business.lancamento.ValorDecimalFormato;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class PedidoValidation implements IPedidoValidation {

    static final int TAMANHO_MAXIMO_CLIENTE = 60;
    static final int TAMANHO_MAXIMO_OBSERVACAO = 100;
    static final int QUANTIDADE_MAXIMA = 999;

    /** Só dígitos ASCII, com DDD: 10 ou 11 números. */
    private static final Pattern TELEFONE = Pattern.compile("[0-9]{10,11}");

    /** Só dígitos ASCII, sem sinal, sem ponto e sem espaço. */
    private static final Pattern SOMENTE_DIGITOS = Pattern.compile("[0-9]+");

    @Override
    public PedidoConferido validar(PedidoEntradaDTO entrada) {
        String cliente = validarCliente(entrada.getCliente());
        String telefone = validarTelefone(entrada.getTelefone());
        List<ItemConferido> itens = validarItens(entrada.getItens());
        BigDecimal total = validarTotal(entrada.getTotal());
        CanalVenda canal = validarCanal(entrada.getCanal());
        FormaPagamento forma = validarFormaPagamento(entrada.getFormaPagamento());
        BigDecimal valorRecebido = validarValorRecebido(entrada.getValorRecebido(), forma, total);
        String observacao = validarObservacao(entrada.getObservacao());
        return new PedidoConferido(cliente, telefone, itens, total, canal, forma, valorRecebido, observacao);
    }

    private String validarCliente(String cliente) {
        String aparado = aparado(cliente);
        if (aparado == null) {
            throw campo("cliente", MensagensPedido.CLIENTE_OBRIGATORIO);
        }
        if (tamanho(aparado) > TAMANHO_MAXIMO_CLIENTE) {
            throw campo("cliente", MensagensPedido.CLIENTE_LONGO);
        }
        return aparado;
    }

    private String validarTelefone(String telefone) {
        String aparado = aparado(telefone);
        if (aparado != null && !TELEFONE.matcher(aparado).matches()) {
            throw campo("telefone", MensagensPedido.TELEFONE_INVALIDO);
        }
        return aparado;
    }

    /**
     * Lista ausente ou vazia; depois cada elemento, na ordem, primeiro o identificador e
     * depois a quantidade; por fim o item repetido, pelo identificador interpretado.
     */
    private List<ItemConferido> validarItens(List<ItemPedidoEntradaDTO> itens) {
        if (itens == null || itens.isEmpty()) {
            throw campo("itens", MensagensPedido.ITENS_OBRIGATORIOS);
        }
        List<ItemConferido> conferidos = new ArrayList<>();
        for (ItemPedidoEntradaDTO item : itens) {
            if (item == null) {
                throw campo("itens", MensagensPedido.ITEM_INVALIDO);
            }
            Long id = IdRotaFormato.interpretar(item.getItemCardapioId())
                    .orElseThrow(() -> campo("itens", MensagensPedido.ITEM_INVALIDO));
            conferidos.add(new ItemConferido(id, quantidade(item.getQuantidade())));
        }
        Set<Long> vistos = new HashSet<>();
        for (ItemConferido item : conferidos) {
            if (!vistos.add(item.itemCardapioId())) {
                throw campo("itens", MensagensPedido.ITEM_REPETIDO);
            }
        }
        return conferidos;
    }

    private int quantidade(String texto) {
        // O limite de tamanho evita estouro na conversão; 999 tem três dígitos e zeros à
        // esquerda continuam valendo até esse tamanho.
        if (texto == null || texto.length() > 9 || !SOMENTE_DIGITOS.matcher(texto).matches()) {
            throw campo("itens", MensagensPedido.QUANTIDADE_INVALIDA);
        }
        int quantidade = Integer.parseInt(texto);
        if (quantidade < 1 || quantidade > QUANTIDADE_MAXIMA) {
            throw campo("itens", MensagensPedido.QUANTIDADE_INVALIDA);
        }
        return quantidade;
    }

    /** Formato, casas decimais e maior que zero têm a mesma mensagem; depois o teto. */
    private BigDecimal validarTotal(String total) {
        BigDecimal valor = ValorDecimalFormato.ler(total)
                .filter(ValorDecimalFormato::casasDecimaisValidas)
                .filter(ValorDecimalFormato::maiorQueZero)
                .orElseThrow(() -> campo("total", MensagensPedido.TOTAL_INVALIDO));
        if (!ValorDecimalFormato.dentroDoTeto(valor)) {
            throw campo("total", MensagensPedido.TOTAL_ACIMA_DO_LIMITE);
        }
        return valor;
    }

    private CanalVenda validarCanal(String canal) {
        if (canal == null || canal.isBlank()) {
            throw campo("canal", MensagensLancamento.CANAL_OBRIGATORIO);
        }
        return CanalVenda.de(canal).orElseThrow(() -> campo("canal", MensagensLancamento.CANAL_INVALIDO));
    }

    private FormaPagamento validarFormaPagamento(String forma) {
        if (forma == null || forma.isBlank()) {
            throw campo("formaPagamento", MensagensLancamento.FORMA_PAGAMENTO_OBRIGATORIA);
        }
        return FormaPagamento.de(forma)
                .orElseThrow(() -> campo("formaPagamento", MensagensLancamento.FORMA_PAGAMENTO_INVALIDA));
    }

    /**
     * Ordem da venda em dinheiro: presença ou proibição conforme a forma, formato, casas
     * decimais, teto e, por fim, menor que o total.
     */
    private BigDecimal validarValorRecebido(String valorRecebido, FormaPagamento forma, BigDecimal total) {
        String aparado = aparado(valorRecebido);
        if (forma != FormaPagamento.DINHEIRO) {
            if (aparado != null) {
                throw campo("valorRecebido", MensagensLancamento.VALOR_RECEBIDO_SO_EM_DINHEIRO);
            }
            return null;
        }
        if (aparado == null) {
            throw campo("valorRecebido", MensagensLancamento.VALOR_RECEBIDO_OBRIGATORIO);
        }
        BigDecimal recebido = ValorDecimalFormato.ler(aparado)
                .orElseThrow(() -> campo("valorRecebido", MensagensLancamento.VALOR_RECEBIDO_INVALIDO));
        if (!ValorDecimalFormato.casasDecimaisValidas(recebido)) {
            throw campo("valorRecebido", MensagensLancamento.VALOR_RECEBIDO_CASAS_DECIMAIS);
        }
        if (!ValorDecimalFormato.dentroDoTeto(recebido)) {
            throw campo("valorRecebido", MensagensLancamento.VALOR_RECEBIDO_ACIMA_DO_LIMITE);
        }
        if (recebido.compareTo(total) < 0) {
            throw campo("valorRecebido", MensagensPedido.VALOR_RECEBIDO_MENOR_QUE_TOTAL);
        }
        return recebido;
    }

    private String validarObservacao(String observacao) {
        String aparada = aparado(observacao);
        if (aparada != null && tamanho(aparada) > TAMANHO_MAXIMO_OBSERVACAO) {
            throw campo("observacao", MensagensPedido.OBSERVACAO_LONGA);
        }
        return aparada;
    }

    /** Apara as pontas; nulo, vazio ou só com espaços vale como ausente. */
    private static String aparado(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        return texto.strip();
    }

    /** Tamanho em caracteres, como o banco conta, e não em unidades de UTF-16. */
    private static int tamanho(String texto) {
        return texto.codePointCount(0, texto.length());
    }

    private static FieldValidationException campo(String campo, String mensagem) {
        return new FieldValidationException(campo, mensagem);
    }
}
