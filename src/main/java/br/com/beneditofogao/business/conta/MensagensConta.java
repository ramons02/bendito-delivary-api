package br.com.beneditofogao.business.conta;

/**
 * Mensagens fixas das contas do administrador (HU-024): as recusas, na ordem da tabela de
 * respostas de erro do contrato de contas, os modelos de log, que levam só os números das
 * contas (nunca usuário, senha ou resumo), os nomes dos campos e o limite de contas.
 */
public final class MensagensConta {

    public static final String USUARIO_OBRIGATORIO = "Informe o usuário.";
    public static final String USUARIO_LONGO = "O usuário pode ter no máximo 60 caracteres.";
    public static final String USUARIO_EM_USO = "Este usuário já está em uso.";
    public static final String USUARIO_IGUAL_AO_ATUAL = "Informe um usuário diferente do atual.";
    public static final String SENHA_OBRIGATORIA = "Informe a senha.";
    public static final String SENHA_CURTA = "A senha precisa ter ao menos 8 caracteres.";
    public static final String SENHA_LONGA = "A senha é longa demais.";
    public static final String CONFIRMACAO_DIFERENTE = "A confirmação precisa ser igual à senha.";
    public static final String SENHA_ATUAL_OBRIGATORIA = "Informe a senha atual.";
    public static final String SENHA_ATUAL_INCORRETA = "Senha atual incorreta.";
    public static final String SENHA_NOVA_IGUAL_A_ATUAL = "A senha nova precisa ser diferente da atual.";
    public static final String CORPO_INVALIDO = "Não foi possível ler o pedido.";
    public static final String DESATIVAR_PROPRIA = "Você não pode desativar a sua própria conta.";
    public static final String REDEFINIR_PROPRIA = "Para trocar a sua senha, use Minha conta.";
    public static final String LIMITE_DE_CONTAS = "O limite de 50 contas foi atingido.";
    public static final String CONTA_NAO_ENCONTRADA = "Conta não encontrada.";

    /** Modelo do log da semeadura, com o número de contas criadas no lugar de {}. */
    public static final String LOG_CONTAS_INICIAIS = "Contas iniciais criadas a partir do ambiente: {}.";
    public static final String LOG_CONTA_CRIADA = "Conta {} criada pela conta {}.";
    public static final String LOG_CONTA_DESATIVADA = "Conta {} desativada pela conta {}.";
    public static final String LOG_CONTA_REATIVADA = "Conta {} reativada pela conta {}.";
    public static final String LOG_SENHA_REDEFINIDA = "Senha da conta {} redefinida pela conta {}.";
    public static final String LOG_USUARIO_TROCADO = "Usuário da conta {} trocado.";
    public static final String LOG_SENHA_TROCADA = "Senha da conta {} trocada.";

    public static final String CAMPO_USUARIO = "usuario";
    public static final String CAMPO_SENHA = "senha";
    public static final String CAMPO_SENHA_NOVA = "senhaNova";
    public static final String CAMPO_SENHA_ATUAL = "senhaAtual";
    public static final String CAMPO_CONFIRMACAO = "confirmacao";

    /** Contas no total, ativas e desativadas, porque nenhuma conta é apagada. */
    public static final int LIMITE_CONTAS = 50;

    private MensagensConta() {
    }
}
