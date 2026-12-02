package br.com.beneditofogao.business.lancamento;

import java.util.Arrays;
import java.util.Optional;

/**
 * Categoria da saída. A sangria é retirada de dinheiro da gaveta e não conta como
 * despesa; as demais categorias são despesas.
 */
public enum CategoriaSaida {

    PAGAMENTO_MOTOBOY("Pagamento de Motoboy"),
    COMPRA_INSUMOS("Compra de Insumos"),
    COMPRA_EMERGENCIAL("Compra Emergencial"),
    OUTRAS_DESPESAS("Outras Despesas"),
    SANGRIA("Sangria");

    private final String nome;

    CategoriaSaida(String nome) {
        this.nome = nome;
    }

    public String getNome() {
        return nome;
    }

    public static Optional<CategoriaSaida> de(String codigo) {
        return Arrays.stream(values())
                .filter(categoria -> categoria.name().equals(codigo))
                .findFirst();
    }
}
