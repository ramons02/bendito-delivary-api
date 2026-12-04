package br.com.beneditofogao.business.cardapio;

import br.com.beneditofogao.core.dtos.BaseDTO;

/** Item na resposta: o preço vai em texto, com duas casas e ponto, como {@code 28.00}. */
public class ItemCardapioDTO extends BaseDTO {

    private String nome;
    private String preco;

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getPreco() { return preco; }
    public void setPreco(String preco) { this.preco = preco; }
}
