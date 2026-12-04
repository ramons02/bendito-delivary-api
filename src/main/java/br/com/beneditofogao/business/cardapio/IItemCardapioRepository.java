package br.com.beneditofogao.business.cardapio;

import br.com.beneditofogao.core.repositories.IGenericRepository;

public interface IItemCardapioRepository extends IGenericRepository<ItemCardapioModel> {

    /**
     * Diz se já existe item com o mesmo nome, sem diferenciar maiúsculas de minúsculas,
     * pela mesma expressão do índice {@code unique_item_cardapio_nome}. O item de
     * {@code idIgnorado} não conta; {@code null} confere todos.
     */
    boolean existeNomeIgual(String nome, Long idIgnorado);

    /** Deixa o item com a situação pedida, mesmo que ele já esteja assim. */
    void definirAtivo(Long id, boolean ativo);
}
