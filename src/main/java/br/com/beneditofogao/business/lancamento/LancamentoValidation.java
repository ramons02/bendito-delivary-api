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
