package br.com.beneditofogao.business.cardapio;

import java.util.List;

/**
 * Cardápio de itens. Os identificadores e o parâmetro {@code inativos} chegam como texto,
 * para que um valor fora do formato receba a recusa do contrato, e não um erro de
 * conversão. Não há exclusão de item.
 */
public interface IItemCardapioService {

    /** Ativos com {@code null} ou {@code false}; todos com {@code true}; outro valor é recusado. */
    List<ItemCardapioDTO> listar(String inativos);

    ItemCardapioDTO buscar(String id);

    ItemCardapioDTO criar(ItemCardapioEntrada entrada);

    /** Grava só o nome e o preço; a situação do item não muda. */
    ItemCardapioDTO atualizar(String id, ItemCardapioEntrada entrada);

    /** Deixa o item inativo; repetir não é erro. */
    ItemCardapioDTO inativar(String id);

    /** Deixa o item ativo; repetir não é erro. */
    ItemCardapioDTO reativar(String id);
}
