package br.com.beneditofogao.business.marca;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.com.beneditofogao.business.marca.IMarcaValidation.MarcaValidada;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Normalização, recusas e ordem do contrato da marca (HU-024, FR-025 e FR-031). */
class MarcaValidationTest {

    static final byte[] PNG = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13};
    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16};
    static final byte[] WEBP = {'R', 'I', 'F', 'F', 30, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' '};

    private final MarcaValidation validation = new MarcaValidation();

    private static MarcaRequest pedido(String nome, String lema, String w1, String w2, String insta, String cor,
                                       String logo) {
        return new MarcaRequest(nome, lema, w1, w2, insta, cor, logo);
    }

    private static MarcaRequest valido() {
        return pedido("Casa da Ana", "Comida de verdade", "62994007655", "6233334444", "casadaana", "ERVA", null);
    }

    private static MarcaRequest comLogo(byte[] logo) {
        return pedido("Casa da Ana", "Comida", null, null, null, "ERVA", Base64.getEncoder().encodeToString(logo));
    }

    private static void recusa(MarcaRequest pedido, String campo, String mensagem, MarcaValidation validation) {
        FieldValidationException e = assertThrows(FieldValidationException.class, () -> validation.validar(pedido));
        assertEquals(campo, e.getField());
        assertEquals(mensagem, e.getMessage());
    }

    private void recusa(MarcaRequest pedido, String campo, String mensagem) {
        recusa(pedido, campo, mensagem, validation);
    }

    private static byte[] png(int tamanho) {
        return Arrays.copyOf(PNG, tamanho);
    }

    @Test
    void pedidoValidoDevolveOModeloSemLogo() {
        MarcaValidada validada = validation.validar(valido());

        MarcaModel marca = validada.marca();
        assertEquals("Casa da Ana", marca.getNome());
        assertEquals("Comida de verdade", marca.getLema());
        assertEquals("62994007655", marca.getWhatsapp1());
        assertEquals("6233334444", marca.getWhatsapp2());
        assertEquals("casadaana", marca.getInstagram());
        assertEquals("ERVA", marca.getCor());
        assertNull(validada.logo());
    }

    @Test
    void normalizaAparaMascaraArrobaMaiusculasECor() {
        MarcaValidada validada = validation.validar(pedido("  Casa da Ana  ", "\tComida de verdade \n",
                "(91) 98888-7777", " (62) 3333-4444 ", "  @CasaDaAna ", "  erva ", null));

        MarcaModel marca = validada.marca();
        assertEquals("Casa da Ana", marca.getNome());
        assertEquals("Comida de verdade", marca.getLema());
        assertEquals("91988887777", marca.getWhatsapp1());
        assertEquals("6233334444", marca.getWhatsapp2());
        assertEquals("casadaana", marca.getInstagram());
        assertEquals("ERVA", marca.getCor());
    }

    @Test
    void opcionaisVaziosViramAusentes() {
        MarcaModel marca = validation.validar(pedido("Casa", "Lema", "", "  ( ) - ", "  @ ", "ceu", "")).marca();

        assertNull(marca.getWhatsapp1());
        assertNull(marca.getWhatsapp2());
        assertNull(marca.getInstagram());
        assertEquals("CEU", marca.getCor());
        assertNull(validation.validar(pedido("Casa", "Lema", null, null, null, "CEU", "   ")).logo());
    }

    @ParameterizedTest
    @ValueSource(strings = {"LARANJA", "TOMATE", "MOSTARDA", "ERVA", "CEU", "GOIABA", "goiaba", "Mostarda"})
    void aceitaAsSeisCores(String cor) {
        assertEquals(cor.toUpperCase(), validation.validar(pedido("Casa", "Lema", null, null, null, cor, null))
                .marca().getCor());
    }

    @Test
    void pedidoNuloValeComoVazio() {
        recusa(null, "nome", MensagensMarca.NOME_OBRIGATORIO);
    }

    @Test
    void nomeVazioOuSoEspacosERecusado() {
        recusa(pedido(null, "Lema", null, null, null, "ERVA", null), "nome", MensagensMarca.NOME_OBRIGATORIO);
        recusa(pedido("   ", "Lema", null, null, null, "ERVA", null), "nome", MensagensMarca.NOME_OBRIGATORIO);
    }

    @Test
    void nomeCom40CaracteresComAcentoAceitoE41Recusado() {
        String quarenta = "ã".repeat(40);
        assertEquals(quarenta, validation.validar(pedido(" " + quarenta + " ", "Lema", null, null, null, "ERVA",
                null)).marca().getNome());
        recusa(pedido("ã".repeat(41), "Lema", null, null, null, "ERVA", null), "nome", MensagensMarca.NOME_LONGO);
    }

    @Test
    void lemaVazioERecusado() {
        recusa(pedido("Casa", "", null, null, null, "ERVA", null), "lema", MensagensMarca.LEMA_OBRIGATORIO);
        recusa(pedido("Casa", null, null, null, null, "ERVA", null), "lema", MensagensMarca.LEMA_OBRIGATORIO);
    }

    @Test
    void lemaCom80CaracteresComAcentoAceitoE81Recusado() {
        String oitenta = "é".repeat(80);
        assertEquals(oitenta, validation.validar(pedido("Casa", oitenta, null, null, null, "ERVA", null))
                .marca().getLema());
        recusa(pedido("Casa", "é".repeat(81), null, null, null, "ERVA", null), "lema", MensagensMarca.LEMA_LONGO);
    }

    @ParameterizedTest
    @CsvSource({"629940076, false", "6299400765, true", "62994007655, true", "629940076551, false",
            "12345, false"})
    void whatsappCom10Ou11Digitos(String numero, boolean aceito) {
        for (String campo : new String[] {"whatsapp1", "whatsapp2"}) {
            MarcaRequest pedido = "whatsapp1".equals(campo)
                    ? pedido("Casa", "Lema", numero, null, null, "ERVA", null)
                    : pedido("Casa", "Lema", null, numero, null, "ERVA", null);
            if (aceito) {
                MarcaModel marca = validation.validar(pedido).marca();
                assertEquals(numero, "whatsapp1".equals(campo) ? marca.getWhatsapp1() : marca.getWhatsapp2());
            } else {
                recusa(pedido, campo, MensagensMarca.WHATSAPP_INVALIDO);
            }
        }
    }

    @Test
    void instagramComEspacoCom31CaracteresOuSimbolosERecusado() {
        recusa(pedido("Casa", "Lema", null, null, "ana souza", "ERVA", null), "instagram",
                MensagensMarca.INSTAGRAM_INVALIDO);
        recusa(pedido("Casa", "Lema", null, null, "a".repeat(31), "ERVA", null), "instagram",
                MensagensMarca.INSTAGRAM_INVALIDO);
        recusa(pedido("Casa", "Lema", null, null, "ana-souza", "ERVA", null), "instagram",
                MensagensMarca.INSTAGRAM_INVALIDO);
        recusa(pedido("Casa", "Lema", null, null, "@@ana", "ERVA", null), "instagram",
                MensagensMarca.INSTAGRAM_INVALIDO);
        assertEquals("a.b_c" + "1".repeat(25), validation.validar(pedido("Casa", "Lema", null, null,
                "@A.B_C" + "1".repeat(25), "ERVA", null)).marca().getInstagram());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "AZUL", "laranja chama", "VERDE"})
    void corForaDaListaOuAusenteERecusada(String cor) {
        recusa(pedido("Casa", "Lema", null, null, null, cor, null), "cor", MensagensMarca.COR_INVALIDA);
    }

    @Test
    void corNulaERecusada() {
        recusa(pedido("Casa", "Lema", null, null, null, null, null), "cor", MensagensMarca.COR_INVALIDA);
    }

    @Test
    void assinaturasDePngJpegEWebpSaoAceitasComOTipo() {
        assertEquals(new LogoMarca(PNG, "image/png"), validation.validar(comLogo(PNG)).logo());
        assertEquals(new LogoMarca(JPEG, "image/jpeg"), validation.validar(comLogo(JPEG)).logo());
        assertEquals(new LogoMarca(WEBP, "image/webp"), validation.validar(comLogo(WEBP)).logo());
    }

    @Test
    void textoComExtensaoDeImagemERecusado() {
        recusa(comLogo("isto é um texto chamado falsa.png".getBytes(StandardCharsets.UTF_8)), "logo",
                MensagensMarca.LOGO_TIPO_INVALIDO);
        recusa(comLogo(new byte[] {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'A', 'V', 'E'}), "logo",
                MensagensMarca.LOGO_TIPO_INVALIDO);
        recusa(comLogo(new byte[] {(byte) 0x89, 0x50}), "logo", MensagensMarca.LOGO_TIPO_INVALIDO);
    }

    @Test
    void base64InvalidoERecusadoComoTipo() {
        recusa(pedido("Casa", "Lema", null, null, null, "ERVA", "isto não é base64!"), "logo",
                MensagensMarca.LOGO_TIPO_INVALIDO);
        recusa(pedido("Casa", "Lema", null, null, null, "ERVA", "data:image/png;base64,iVBORw0KGgo="), "logo",
                MensagensMarca.LOGO_TIPO_INVALIDO);
    }

    @Test
    void umMegabyteExatoAceitoEUmByteAMaisRecusado() {
        LogoMarca aceita = validation.validar(comLogo(png(1_048_576))).logo();
        assertEquals(1_048_576, aceita.conteudo().length);
        assertArrayEquals(png(1_048_576), aceita.conteudo());

        recusa(comLogo(png(1_048_577)), "logo", MensagensMarca.LOGO_GRANDE);
    }

    @Test
    void tipoEConferidoAntesDoTamanho() {
        byte[] grandeETexto = new byte[1_048_577];
        Arrays.fill(grandeETexto, (byte) 'a');

        recusa(comLogo(grandeETexto), "logo", MensagensMarca.LOGO_TIPO_INVALIDO);
    }

    @Test
    void ordemNomeLemaWhatsapp1Whatsapp2InstagramCorLogo() {
        String logoRuim = "!!!";
        recusa(pedido("", "", "1", "1", "a b", "X", logoRuim), "nome", MensagensMarca.NOME_OBRIGATORIO);
        recusa(pedido("Casa", "", "1", "1", "a b", "X", logoRuim), "lema", MensagensMarca.LEMA_OBRIGATORIO);
        recusa(pedido("Casa", "Lema", "1", "1", "a b", "X", logoRuim), "whatsapp1", MensagensMarca.WHATSAPP_INVALIDO);
        recusa(pedido("Casa", "Lema", null, "1", "a b", "X", logoRuim), "whatsapp2", MensagensMarca.WHATSAPP_INVALIDO);
        recusa(pedido("Casa", "Lema", null, null, "a b", "X", logoRuim), "instagram",
                MensagensMarca.INSTAGRAM_INVALIDO);
        recusa(pedido("Casa", "Lema", null, null, null, "X", logoRuim), "cor", MensagensMarca.COR_INVALIDA);
        recusa(pedido("Casa", "Lema", null, null, null, "ERVA", logoRuim), "logo", MensagensMarca.LOGO_TIPO_INVALIDO);
    }

    @Test
    void mensagensSaoAsDoContrato() {
        assertEquals("Informe o nome da marca.", MensagensMarca.NOME_OBRIGATORIO);
        assertEquals("O nome da marca pode ter no máximo 40 caracteres.", MensagensMarca.NOME_LONGO);
        assertEquals("Informe o lema.", MensagensMarca.LEMA_OBRIGATORIO);
        assertEquals("O lema pode ter no máximo 80 caracteres.", MensagensMarca.LEMA_LONGO);
        assertEquals("Informe o WhatsApp com DDD, 10 ou 11 números.", MensagensMarca.WHATSAPP_INVALIDO);
        assertEquals("Use só letras, números, ponto e sublinhado, até 30 caracteres.",
                MensagensMarca.INSTAGRAM_INVALIDO);
        assertEquals("Escolha uma cor da lista.", MensagensMarca.COR_INVALIDA);
        assertEquals("Envie uma imagem PNG, JPEG ou WebP.", MensagensMarca.LOGO_TIPO_INVALIDO);
        assertEquals("A imagem pode ter no máximo 1 MB.", MensagensMarca.LOGO_GRANDE);
        assertEquals("Não foi possível ler a identidade da marca.", MensagensMarca.CORPO_INVALIDO_MARCA);
        assertEquals("A marca usa a logo padrão.", MensagensMarca.LOGO_PADRAO);
        assertEquals("Identidade da marca salva pela conta {}.", MensagensMarca.LOG_MARCA_SALVA);
        assertEquals("Identidade da marca restaurada pela conta {}.", MensagensMarca.LOG_MARCA_RESTAURADA);
    }

    @Test
    void textosLongosNaoVazamNoToStringDoPedidoNemDaLogo() {
        MarcaRequest pedido = comLogo(PNG);
        assertEquals("MarcaRequest[nome=Casa da Ana, cor=ERVA, logo=presente]", pedido.toString());
        assertEquals("LogoMarca[tipo=image/png, bytes=12]", new LogoMarca(PNG, "image/png").toString());
    }
}
