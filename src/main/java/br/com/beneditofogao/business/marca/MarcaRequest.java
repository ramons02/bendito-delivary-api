package br.com.beneditofogao.business.marca;

/**
 * Corpo de {@code PUT /api/v1/marca}. Todos os campos chegam como texto, inclusive a cor; campo
 * ausente ou nulo vale como vazio. {@code logo} é a imagem em Base64; ausente, mantém a atual.
 */
public record MarcaRequest(String nome, String lema, String whatsapp1, String whatsapp2, String instagram, String cor,
                           String logo) {

    /** Sem o conteúdo da imagem, para ela nunca ir a um log. */
    @Override
    public String toString() {
        return "MarcaRequest[nome=" + nome + ", cor=" + cor + ", logo=" + (logo == null ? "ausente" : "presente")
                + "]";
    }
}
