package br.com.beneditofogao.business.marca;

/**
 * Mensagens fixas da identidade da marca (HU-024, História 4): as 11 recusas, na ordem da tabela
 * de respostas de erro do contrato da marca, e os 2 modelos de log, que levam só o número da
 * conta (nunca a imagem nem os campos).
 */
public final class MensagensMarca {

    public static final String NOME_OBRIGATORIO = "Informe o nome da marca.";
    public static final String NOME_LONGO = "O nome da marca pode ter no máximo 40 caracteres.";
    public static final String LEMA_OBRIGATORIO = "Informe o lema.";
    public static final String LEMA_LONGO = "O lema pode ter no máximo 80 caracteres.";
    public static final String WHATSAPP_INVALIDO = "Informe o WhatsApp com DDD, 10 ou 11 números.";
    public static final String INSTAGRAM_INVALIDO = "Use só letras, números, ponto e sublinhado, até 30 caracteres.";
    public static final String COR_INVALIDA = "Escolha uma cor da lista.";
    public static final String LOGO_TIPO_INVALIDO = "Envie uma imagem PNG, JPEG ou WebP.";
    public static final String LOGO_GRANDE = "A imagem pode ter no máximo 1 MB.";
    public static final String CORPO_INVALIDO_MARCA = "Não foi possível ler a identidade da marca.";
    public static final String LOGO_PADRAO = "A marca usa a logo padrão.";

    /** Modelo do log da gravação, com o número da conta no lugar de {}. */
    public static final String LOG_MARCA_SALVA = "Identidade da marca salva pela conta {}.";
    /** Modelo do log da restauração, com o número da conta no lugar de {}. */
    public static final String LOG_MARCA_RESTAURADA = "Identidade da marca restaurada pela conta {}.";

    private MensagensMarca() {
    }
}
