package br.com.beneditofogao.business.marca;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.util.Base64;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Normaliza antes de conferir: nome e lema aparados; WhatsApp só com os dígitos; Instagram
 * aparado, sem o {@code @} inicial e em minúsculas; cor aparada e em maiúsculas. Vazio, depois
 * de normalizado, vale como ausente. Os tamanhos contam pontos de código (um acento vale um
 * caractere). A logo é Base64; inválido vale como tipo inválido.
 */
@Component
public class MarcaValidation implements IMarcaValidation {

    static final int NOME_MAXIMO = 40;
    static final int LEMA_MAXIMO = 80;
    static final int LOGO_MAXIMA_BYTES = 1_048_576;

    static final String CAMPO_NOME = "nome";
    static final String CAMPO_LEMA = "lema";
    static final String CAMPO_WHATSAPP1 = "whatsapp1";
    static final String CAMPO_WHATSAPP2 = "whatsapp2";
    static final String CAMPO_INSTAGRAM = "instagram";
    static final String CAMPO_COR = "cor";
    static final String CAMPO_LOGO = "logo";

    private static final Pattern NAO_DIGITO = Pattern.compile("[^0-9]");
    private static final Pattern WHATSAPP = Pattern.compile("^[0-9]{10,11}$");
    private static final Pattern INSTAGRAM = Pattern.compile("^[a-z0-9._]{1,30}$");

    @Override
    public MarcaValidada validar(MarcaRequest pedido) {
        MarcaRequest p = pedido == null ? new MarcaRequest(null, null, null, null, null, null, null) : pedido;
        MarcaModel marca = new MarcaModel();
        marca.setNome(texto(CAMPO_NOME, p.nome(), NOME_MAXIMO, MensagensMarca.NOME_OBRIGATORIO,
                MensagensMarca.NOME_LONGO));
        marca.setLema(texto(CAMPO_LEMA, p.lema(), LEMA_MAXIMO, MensagensMarca.LEMA_OBRIGATORIO,
                MensagensMarca.LEMA_LONGO));
        marca.setWhatsapp1(whatsapp(CAMPO_WHATSAPP1, p.whatsapp1()));
        marca.setWhatsapp2(whatsapp(CAMPO_WHATSAPP2, p.whatsapp2()));
        marca.setInstagram(instagram(p.instagram()));
        marca.setCor(cor(p.cor()));
        return new MarcaValidada(marca, logo(p.logo()));
    }

    private static String texto(String campo, String valor, int maximo, String obrigatorio, String longo) {
        String aparado = valor == null ? "" : valor.strip();
        if (aparado.isEmpty()) {
            throw new FieldValidationException(campo, obrigatorio);
        }
        if (aparado.codePointCount(0, aparado.length()) > maximo) {
            throw new FieldValidationException(campo, longo);
        }
        return aparado;
    }

    private static String whatsapp(String campo, String valor) {
        String digitos = valor == null ? "" : NAO_DIGITO.matcher(valor).replaceAll("");
        if (digitos.isEmpty()) {
            return null;
        }
        if (!WHATSAPP.matcher(digitos).matches()) {
            throw new FieldValidationException(campo, MensagensMarca.WHATSAPP_INVALIDO);
        }
        return digitos;
    }

    private static String instagram(String valor) {
        String normalizado = valor == null ? "" : valor.strip();
        if (normalizado.startsWith("@")) {
            normalizado = normalizado.substring(1);
        }
        normalizado = normalizado.toLowerCase(Locale.ROOT);
        if (normalizado.isEmpty()) {
            return null;
        }
        if (!INSTAGRAM.matcher(normalizado).matches()) {
            throw new FieldValidationException(CAMPO_INSTAGRAM, MensagensMarca.INSTAGRAM_INVALIDO);
        }
        return normalizado;
    }

    private static String cor(String valor) {
        String codigo = valor == null ? "" : valor.strip().toUpperCase(Locale.ROOT);
        if (!CoresMarca.valida(codigo)) {
            throw new FieldValidationException(CAMPO_COR, MensagensMarca.COR_INVALIDA);
        }
        return codigo;
    }

    /** Ausente ou vazio mantém a logo atual; senão decodifica, confere o tipo e depois o tamanho. */
    private static LogoMarca logo(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        byte[] conteudo;
        try {
            conteudo = Base64.getDecoder().decode(valor.strip());
        } catch (IllegalArgumentException e) {
            throw new FieldValidationException(CAMPO_LOGO, MensagensMarca.LOGO_TIPO_INVALIDO);
        }
        TipoImagem tipo = TipoImagem.detectar(conteudo)
                .orElseThrow(() -> new FieldValidationException(CAMPO_LOGO, MensagensMarca.LOGO_TIPO_INVALIDO));
        if (conteudo.length > LOGO_MAXIMA_BYTES) {
            throw new FieldValidationException(CAMPO_LOGO, MensagensMarca.LOGO_GRANDE);
        }
        return new LogoMarca(conteudo, tipo.tipoConteudo());
    }
}
