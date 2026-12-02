package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import br.com.beneditofogao.core.validations.GenericValidation;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class LancamentoValidation extends GenericValidation<LancamentoDTO>
        implements ILancamentoValidation {

    static final int TAMANHO_MAXIMO_DESCRICAO = 80;
    static final BigDecimal VALOR_MAXIMO = new BigDecimal("99999.99");

    private static final Pattern VALOR_DECIMAL = Pattern.compile("-?\\d+(\\.\\d*)?");
    private static final String TIPO_VENDA = "VENDA";

    @Override
    public void validar(LancamentoDTO entrada) {
        validarTipo(entrada);
        validarValor(entrada);
        validarCanal(entrada);
        validarFormaPagamento(entrada);
        validarValorRecebido(entrada);
        validarDescricao(entrada);
    }

    private void validarTipo(LancamentoDTO entrada) {
        if (entrada.getTipo() == null || !TIPO_VENDA.equals(entrada.getTipo())) {
            throw campo("tipo", MensagensLancamento.TIPO_INVALIDO);
        }
    }

    private void validarValor(LancamentoDTO entrada) {
        BigDecimal valor = lerValor(entrada.getValor());
        if (valor.scale() > 2) {
            throw campo("valor", MensagensLancamento.VALOR_CASAS_DECIMAIS);
        }
        if (valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw campo("valor", MensagensLancamento.VALOR_MAIOR_QUE_ZERO);
        }
        if (valor.compareTo(VALOR_MAXIMO) > 0) {
            throw campo("valor", MensagensLancamento.VALOR_ACIMA_DO_LIMITE);
        }
    }

    private BigDecimal lerValor(String valor) {
        if (valor == null) {
            throw campo("valor", MensagensLancamento.VALOR_INVALIDO);
        }
        String texto = valor.trim();
        if (!VALOR_DECIMAL.matcher(texto).matches()) {
            throw campo("valor", MensagensLancamento.VALOR_INVALIDO);
        }
        try {
            return new BigDecimal(texto);
        } catch (NumberFormatException e) {
            throw campo("valor", MensagensLancamento.VALOR_INVALIDO);
        }
    }

    private void validarCanal(LancamentoDTO entrada) {
        if (entrada.getCanal() == null || entrada.getCanal().isBlank()) {
            throw campo("canal", MensagensLancamento.CANAL_OBRIGATORIO);
        }
        if (CanalVenda.de(entrada.getCanal()).isEmpty()) {
            throw campo("canal", MensagensLancamento.CANAL_INVALIDO);
        }
    }

    private void validarFormaPagamento(LancamentoDTO entrada) {
        if (entrada.getFormaPagamento() == null || entrada.getFormaPagamento().isBlank()) {
            throw campo("formaPagamento", MensagensLancamento.FORMA_PAGAMENTO_OBRIGATORIA);
        }
        if (FormaPagamento.de(entrada.getFormaPagamento()).isEmpty()) {
            throw campo("formaPagamento", MensagensLancamento.FORMA_PAGAMENTO_INVALIDA);
        }
    }

    /**
     * Só é conferido depois de valor e forma de pagamento válidos, porque a regra
     * depende dos dois. Ordem: presença ou proibição, formato, casas decimais, teto
     * e menor que o valor da venda.
     */
    private void validarValorRecebido(LancamentoDTO entrada) {
        boolean dinheiro = FormaPagamento.DINHEIRO.name().equals(entrada.getFormaPagamento());
        String texto = entrada.getValorRecebido() == null ? null : entrada.getValorRecebido().trim();
        boolean ausente = texto == null || texto.isEmpty();

        if (!dinheiro) {
            if (!ausente) {
                throw campo("valorRecebido", MensagensLancamento.VALOR_RECEBIDO_SO_EM_DINHEIRO);
            }
            return;
        }
        if (ausente) {
            throw campo("valorRecebido", MensagensLancamento.VALOR_RECEBIDO_OBRIGATORIO);
        }
        if (!VALOR_DECIMAL.matcher(texto).matches()) {
            throw campo("valorRecebido", MensagensLancamento.VALOR_RECEBIDO_INVALIDO);
        }
        BigDecimal recebido;
        try {
            recebido = new BigDecimal(texto);
        } catch (NumberFormatException e) {
            throw campo("valorRecebido", MensagensLancamento.VALOR_RECEBIDO_INVALIDO);
        }
        if (recebido.scale() > 2) {
            throw campo("valorRecebido", MensagensLancamento.VALOR_RECEBIDO_CASAS_DECIMAIS);
        }
        if (recebido.compareTo(VALOR_MAXIMO) > 0) {
            throw campo("valorRecebido", MensagensLancamento.VALOR_RECEBIDO_ACIMA_DO_LIMITE);
        }
        if (recebido.compareTo(interpretarValor(entrada.getValor())) < 0) {
            throw campo("valorRecebido", MensagensLancamento.VALOR_RECEBIDO_MENOR_QUE_VENDA);
        }
    }

    @Override
    public BigDecimal interpretarValorRecebido(String valorRecebido) {
        if (valorRecebido == null || valorRecebido.isBlank()) {
            return null;
        }
        return new BigDecimal(valorRecebido.trim()).setScale(2, RoundingMode.UNNECESSARY);
    }

    private void validarDescricao(LancamentoDTO entrada) {
        String descricao = normalizarDescricao(entrada.getDescricao());
        if (descricao != null && descricao.length() > TAMANHO_MAXIMO_DESCRICAO) {
            throw campo("descricao", MensagensLancamento.DESCRICAO_LONGA);
        }
    }

    @Override
    public BigDecimal interpretarValor(String valor) {
        return new BigDecimal(valor.trim()).setScale(2, RoundingMode.UNNECESSARY);
    }

    @Override
    public CanalVenda interpretarCanal(String canal) {
        return CanalVenda.valueOf(canal);
    }

    @Override
    public FormaPagamento interpretarFormaPagamento(String formaPagamento) {
        return FormaPagamento.valueOf(formaPagamento);
    }

    @Override
    public String normalizarDescricao(String descricao) {
        if (descricao == null || descricao.isBlank()) {
            return null;
        }
        return descricao.trim();
    }

    private FieldValidationException campo(String campo, String mensagem) {
        return new FieldValidationException(campo, mensagem);
    }
}
