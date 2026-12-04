package br.com.beneditofogao.business.cardapio;

import br.com.beneditofogao.core.repositories.IGenericRepository;
import java.util.Collection;
import java.util.List;

public interface IItemCardapioRepository extends IGenericRepository<ItemCardapioModel> {

    /**
     * Diz se já existe item com o mesmo nome, sem diferenciar maiúsculas de minúsculas,
     * pela mesma expressão do índice {@code unique_item_cardapio_nome}. O item de
     * {@code idIgnorado} não conta; {@code null} confere todos.
     */
    boolean existeNomeIgual(String nome, Long idIgnorado);

    /** Deixa o item com a situação pedida, mesmo que ele já esteja assim. */
    void definirAtivo(Long id, boolean ativo);

    /**
     * Itens com os identificadores pedidos, ativos ou não, lidos com {@code FOR SHARE}
     * para que nome, preço e situação não mudem até o fim da transação do pedido.
     * Identificador sem item não aparece no resultado.
     */
    List<ItemCardapioModel> listarPorIdsParaPedido(Collection<Long> ids);
}
