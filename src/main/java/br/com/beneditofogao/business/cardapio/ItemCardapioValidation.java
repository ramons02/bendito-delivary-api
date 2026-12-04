package br.com.beneditofogao.business.cardapio;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import br.com.beneditofogao.core.validations.GenericValidation;
import java.math.BigDecimal;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Campos do cadastro e da alteração de um item, já normalizados pelo serviço (pontas
 * aparadas, texto vazio como ausente). A ordem é a do contrato: nome (ausente, tamanho),
 * depois preço (formato, casas decimais, maior que zero, teto). Só a primeira recusa sai.
 */
@Component
public class ItemCardapioValidation extends GenericValidation<ItemCardapioEntrada>
        implements IItemCardapioValidation {

    static final int TAMANHO_MAXIMO_NOME = 60;
    static final BigDecimal PRECO_MAXIMO = new BigDecimal("99999.99");

    private static final Pattern PRECO_DECIMAL = Pattern.compile("-?[0-9]+(\\.[0-9]*)?");

    @Override
    public void validar(ItemCardapioEntrada entrada) {
        validarNome(entrada.nome());
        validarPreco(entrada.preco());
    }

    private void validarNome(String nome) {
        if (nome == null || nome.isEmpty()) {
            throw campo(MensagensCardapio.CAMPO_NOME, MensagensCardapio.NOME_OBRIGATORIO);
        }
        // Contado em pontos de código, como a coluna VARCHAR(60) do banco conta.
        if (nome.codePointCount(0, nome.length()) > TAMANHO_MAXIMO_NOME) {
            throw campo(MensagensCardapio.CAMPO_NOME, MensagensCardapio.NOME_LONGO);
        }
    }

    private void validarPreco(String texto) {
        if (texto == null || !PRECO_DECIMAL.matcher(texto).matches()) {
            throw campo(MensagensCardapio.CAMPO_PRECO, MensagensCardapio.PRECO_INVALIDO);
        }
        BigDecimal preco = new BigDecimal(texto);
        if (preco.scale() > 2) {
            throw campo(MensagensCardapio.CAMPO_PRECO, MensagensCardapio.PRECO_CASAS_DECIMAIS);
        }
        if (preco.compareTo(BigDecimal.ZERO) <= 0) {
            throw campo(MensagensCardapio.CAMPO_PRECO, MensagensCardapio.PRECO_MAIOR_QUE_ZERO);
        }
        if (preco.compareTo(PRECO_MAXIMO) > 0) {
            throw campo(MensagensCardapio.CAMPO_PRECO, MensagensCardapio.PRECO_ACIMA_DO_LIMITE);
        }
    }

    private static FieldValidationException campo(String campo, String mensagem) {
        return new FieldValidationException(campo, mensagem);
    }
}
