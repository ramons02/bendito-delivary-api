package br.com.beneditofogao.business.sessao;

/**
 * Mensagens fixas da sessão do administrador (HU-013). As de recusa voltam no corpo
 * das respostas; as de log não levam o usuário digitado, a senha nem o código da sessão.
 */
public final class MensagensSessao {

    public static final String CREDENCIAIS_OBRIGATORIAS = "Informe o usuário e a senha.";
    /** Corpo da entrada ausente ou que não é JSON legível: não é campo em branco. */
    public static final String CORPO_INVALIDO = "Não foi possível ler o pedido de entrada.";
    public static final String CREDENCIAIS_INVALIDAS = "Usuário ou senha incorretos.";
    public static final String LOGIN_BLOQUEADO = "Muitas tentativas erradas. Tente de novo em instantes.";
    public static final String NAO_AUTENTICADO = "Faça o login para continuar.";

    public static final String LOG_ENTRADA = "Entrada do administrador.";
    public static final String LOG_SAIDA = "Saída do administrador.";
    public static final String LOG_TENTATIVA_RECUSADA = "Tentativa de acesso recusada.";
    /** Modelo do log do início do bloqueio, com o número de segundos no lugar de {}. */
    public static final String LOG_BLOQUEIO = "Login bloqueado por {} segundos.";

    private MensagensSessao() {
    }
}
