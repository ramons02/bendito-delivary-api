package br.com.beneditofogao.business.conta;

import java.time.OffsetDateTime;

/**
 * Conta na lista e nas respostas de Contas. Sem campo de senha nem de resumo.
 * {@code ultimoAcesso} é o início da sessão mais recente da conta, nulo se nunca entrou;
 * {@code propria} é {@code true} só na conta da sessão.
 */
public record ContaDTO(Long id, String usuario, boolean ativa, OffsetDateTime ultimoAcesso, boolean propria) {
}
