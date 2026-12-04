package br.com.beneditofogao.business.conta;

/**
 * Regras de campo das contas (contrato de contas, "Regras de campo"), na ordem dos campos do
 * contrato: o primeiro campo recusado lança {@code FieldValidationException} com o nome do campo e
 * a mensagem fixa de {@link MensagensConta}. Pedido nulo vale como todos os campos vazios.
 */
public interface IContaValidation {

    /** Confere usuário, senha e confirmação; devolve o usuário aparado e em minúsculas. */
    String validarNovaConta(NovaContaRequest pedido);

    /** Confere senha e confirmação. */
    void validarRedefinicao(RedefinicaoSenhaRequest pedido);

    /** Confere senha atual, senha nova e confirmação. */
    void validarTrocaSenha(TrocaSenhaRequest pedido);

    /** Confere usuário e senha atual; devolve o usuário aparado e em minúsculas. */
    String validarTrocaUsuario(TrocaUsuarioRequest pedido);
}
