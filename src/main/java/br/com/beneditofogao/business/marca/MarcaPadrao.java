package br.com.beneditofogao.business.marca;

/**
 * Identidade padrão da marca (FR-026, Artigo III): os mesmos valores da linha inserida pela
 * migração V16, gravados de novo por {@code restaurar()}. A logo padrão é a {@code logo.jpeg} da
 * tela, por isso aqui não há imagem.
 */
public final class MarcaPadrao {

    public static final String NOME = "Bendito Fogão";
    public static final String LEMA = "Feito no dia, feito com amor!";
    public static final String WHATSAPP1 = "62994007655";
    public static final String WHATSAPP2 = "62993239352";
    public static final String INSTAGRAM = "benditofogaocaseiro2026";
    public static final String COR = CoresMarca.LARANJA;

    private MarcaPadrao() {
    }

    /** Modelo com os valores padrão e sem logo própria. */
    public static MarcaModel modelo() {
        MarcaModel marca = new MarcaModel();
        marca.setNome(NOME);
        marca.setLema(LEMA);
        marca.setWhatsapp1(WHATSAPP1);
        marca.setWhatsapp2(WHATSAPP2);
        marca.setInstagram(INSTAGRAM);
        marca.setCor(COR);
        marca.setLogoVersao(null);
        return marca;
    }
}
