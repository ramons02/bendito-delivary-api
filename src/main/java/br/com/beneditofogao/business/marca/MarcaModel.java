package br.com.beneditofogao.business.marca;

import br.com.beneditofogao.core.domains.BaseModel;

/**
 * Linha única de {@code marca}, sem a imagem, que só sai pela rota da logo. {@code logoVersao}
 * é nulo sem logo própria; com logo própria, o número que muda a cada troca. Os campos opcionais
 * ficam nulos quando vazios.
 */
public class MarcaModel extends BaseModel {

    private String nome;
    private String lema;
    private String whatsapp1;
    private String whatsapp2;
    private String instagram;
    private String cor;
    private Integer logoVersao;

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getLema() {
        return lema;
    }

    public void setLema(String lema) {
        this.lema = lema;
    }

    public String getWhatsapp1() {
        return whatsapp1;
    }

    public void setWhatsapp1(String whatsapp1) {
        this.whatsapp1 = whatsapp1;
    }

    public String getWhatsapp2() {
        return whatsapp2;
    }

    public void setWhatsapp2(String whatsapp2) {
        this.whatsapp2 = whatsapp2;
    }

    public String getInstagram() {
        return instagram;
    }

    public void setInstagram(String instagram) {
        this.instagram = instagram;
    }

    public String getCor() {
        return cor;
    }

    public void setCor(String cor) {
        this.cor = cor;
    }

    public Integer getLogoVersao() {
        return logoVersao;
    }

    public void setLogoVersao(Integer logoVersao) {
        this.logoVersao = logoVersao;
    }

    @Override
    public String toString() {
        return "MarcaModel[nome=" + nome + ", cor=" + cor + ", logoVersao=" + logoVersao + "]";
    }
}
