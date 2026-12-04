package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import br.com.beneditofogao.core.validations.GenericValidation;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Component;

@Component
public class LancamentoValidation extends GenericValidation<LancamentoDTO>
        implements ILancamentoValidation {

    static final int TAMANHO_MAXIMO_DESCRICAO = 80;

    @Override
    public void validar(LancamentoDTO entrada) {
        String tipo = entrada.getTipo();
        if (LancamentoTipo.SAIDA.name().equals(tipo)) {
            validarSaida(entrada);
            return;
        }
        validarVenda(entrada);
    }

    @Override
    public void validarVenda(LancamentoDTO entrada) {
        if (!LancamentoTipo.VENDA.name().equals(entrada.getTipo())) {
            throw campo("tipo", MensagensLancamento.TIPO_INVALIDO);
        }
        validarValor(entrada, MensagensLancamento.VALOR_ACIMA_DO_LIMITE);
        validarCanal(entrada);
        validarFormaPagamento(entrada);
        validarValorRecebido(entrada);
        if (presente(entrada.getCategoria())) {
            throw campo("categoria", MensagensLancamento.CATEGORIA_SO_SAIDA);
        }
        if (presente(entrada.getOrigemRecurso())) {
            throw campo("origemRecurso", MensagensLancamento.ORIGEM_RECURSO_SO_SAIDA);
        }
        validarDescricao(entrada);
    }

    /**
     * Saída: os campos da venda só são conferidos quanto à proibição. Dentro da
     * origem do recurso, a ordem é ausência, valor fora da lista e regra da sangria.
     */
    private void validarSaida(LancamentoDTO entrada) {
        validarValor(entrada, MensagensLancamento.VALOR_SAIDA_ACIMA_DO_LIMITE);
        if (presente(entrada.getCanal())) {
            throw campo("canal", MensagensLancamento.CANAL_SO_VENDA);
        }
        if (presente(entrada.getFormaPagamento())) {
            throw campo("formaPagamento", MensagensLancamento.FORMA_PAGAMENTO_SO_VENDA);
        }
        if (presente(entrada.getValorRecebido())) {
            throw campo("valorRecebido", MensagensLancamento.VALOR_RECEBIDO_SO_VENDA);
        }

        if (!presente(entrada.getCategoria())) {
            throw campo("categoria", MensagensLancamento.CATEGORIA_OBRIGATORIA);
        }
        CategoriaSaida categoria = CategoriaSaida.de(entrada.getCategoria())
                .orElseThrow(() -> campo("categoria", MensagensLancamento.CATEGORIA_INVALIDA));

        if (presente(entrada.getOrigemRecurso())) {
            OrigemRecurso origem = OrigemRecurso.de(entrada.getOrigemRecurso())
                    .orElseThrow(() -> campo("origemRecurso", MensagensLancamento.ORIGEM_RECURSO_INVALIDA));
            if (categoria == CategoriaSaida.SANGRIA && origem != OrigemRecurso.GAVETA) {
                throw campo("origemRecurso", MensagensLancamento.SANGRIA_SO_GAVETA);
            }
        } else if (categoria != CategoriaSaida.SANGRIA) {
            throw campo("origemRecurso", MensagensLancamento.ORIGEM_RECURSO_OBRIGATORIA);
        }

        validarDescricao(entrada);
    }

    private void validarValor(LancamentoDTO entrada, String mensagemTeto) {
        BigDecimal valor = ValorDecimalFormato.ler(entrada.getValor())
                .orElseThrow(() -> campo("valor", MensagensLancamento.VALOR_INVALIDO));
        if (!ValorDecimalFormato.casasDecimaisValidas(valor)) {
            throw campo("valor", MensagensLancamento.VALOR_CASAS_DECIMAIS);
        }
        if (!ValorDecimalFormato.maiorQueZero(valor)) {
            throw campo("valor", MensagensLancamento.VALOR_MAIOR_QUE_ZERO);
        }
        if (!ValorDecimalFormato.dentroDoTeto(valor)) {
            throw campo("valor", mensagemTeto);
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
        BigDecimal recebido = ValorDecimalFormato.ler(texto)
                .orElseThrow(() -> campo("valorRecebido", MensagensLancamento.VALOR_RECEBIDO_INVALIDO));
        if (!ValorDecimalFormato.casasDecimaisValidas(recebido)) {
            throw campo("valorRecebido", MensagensLancamento.VALOR_RECEBIDO_CASAS_DECIMAIS);
        }
        if (!ValorDecimalFormato.dentroDoTeto(recebido)) {
            throw campo("valorRecebido", MensagensLancamento.VALOR_RECEBIDO_ACIMA_DO_LIMITE);
        }
        if (recebido.compareTo(interpretarValor(entrada.getValor())) < 0) {
            throw campo("valorRecebido", MensagensLancamento.VALOR_RECEBIDO_MENOR_QUE_VENDA);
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

    @Override
    public BigDecimal interpretarValorRecebido(String valorRecebido) {
        if (valorRecebido == null || valorRecebido.isBlank()) {
            return null;
        }
        return new BigDecimal(valorRecebido.trim()).setScale(2, RoundingMode.UNNECESSARY);
    }

    @Override
    public CategoriaSaida interpretarCategoria(String categoria) {
        return CategoriaSaida.valueOf(categoria);
    }

    @Override
    public OrigemRecurso interpretarOrigemRecurso(String origemRecurso, CategoriaSaida categoria) {
        if (!presente(origemRecurso)) {
            return categoria == CategoriaSaida.SANGRIA ? OrigemRecurso.GAVETA : null;
        }
        return OrigemRecurso.valueOf(origemRecurso);
    }

    /** Nulo, vazio ou só com espaços vale como ausente. */
    private boolean presente(String texto) {
        return texto != null && !texto.isBlank();
    }

    private FieldValidationException campo(String campo, String mensagem) {
        return new FieldValidationException(campo, mensagem);
    }
}
