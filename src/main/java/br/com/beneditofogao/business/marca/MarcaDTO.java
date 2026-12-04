package br.com.beneditofogao.business.marca;

/**
 * Identidade da marca nas respostas de leitura, gravação e restauração. Os opcionais vêm nulos
 * quando vazios; {@code cor} é o código; {@code logoVersao} é nulo sem logo própria.
 */
public record MarcaDTO(String nome, String lema, String whatsapp1, String whatsapp2, String instagram, String cor,
                       Integer logoVersao) {

    /** A resposta a partir da linha lida do banco. */
    public static MarcaDTO de(MarcaModel marca) {
        return new MarcaDTO(marca.getNome(), marca.getLema(), marca.getWhatsapp1(), marca.getWhatsapp2(),
                marca.getInstagram(), marca.getCor(), marca.getLogoVersao());
    }
}
