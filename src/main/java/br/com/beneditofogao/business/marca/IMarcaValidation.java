package br.com.beneditofogao.business.marca;

/**
 * Normalização e regras de campo da identidade da marca, na ordem do contrato da marca: nome,
 * lema, WhatsApp 1, WhatsApp 2, Instagram, cor e logo (tipo pela assinatura, depois tamanho). O
 * primeiro campo recusado lança {@code FieldValidationException} com o nome do campo e a
 * mensagem fixa de {@link MensagensMarca}. Pedido nulo vale como todos os campos vazios.
 */
public interface IMarcaValidation {

    /** Confere o pedido e devolve o modelo normalizado e a logo decodificada, nula sem logo nova. */
    MarcaValidada validar(MarcaRequest pedido);

    /** Resultado da validação: o modelo a gravar e a logo nova, ou nula para manter a atual. */
    record MarcaValidada(MarcaModel marca, LogoMarca logo) {
    }
}
