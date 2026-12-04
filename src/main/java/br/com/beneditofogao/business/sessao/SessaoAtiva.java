package br.com.beneditofogao.business.sessao;

/**
 * Sessão válida de uma conta ativa, guardada pelo {@link SessaoFiltro} no atributo
 * {@link SessaoFiltro#ATRIBUTO_SESSAO} do pedido. Fica só no servidor: diz a conta e a sessão
 * em uso, com o usuário atual da conta.
 */
public record SessaoAtiva(Long sessaoId, Long contaId, String usuario, long segundosRestantes) {
}
