package br.com.beneditofogao.business.cardapio;

import br.com.beneditofogao.core.domains.BaseModel;
import jakarta.persistence.Column;
import java.math.BigDecimal;

public class ItemCardapioModel extends BaseModel {

    @Column(name = "nome")
    private String nome;

    @Column(name = "preco")
    private BigDecimal preco;

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public BigDecimal getPreco() { return preco; }
    public void setPreco(BigDecimal preco) { this.preco = preco; }
}
