package br.com.beneditofogao.business.cardapio;

import br.com.beneditofogao.core.dtos.BaseDTO;
import java.math.BigDecimal;

public class ItemCardapioDTO extends BaseDTO {

    private String nome;
    private BigDecimal preco;

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public BigDecimal getPreco() { return preco; }
    public void setPreco(BigDecimal preco) { this.preco = preco; }
}
