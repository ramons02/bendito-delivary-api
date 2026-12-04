package br.com.beneditofogao.business.conta;

import br.com.beneditofogao.business.dia.IdRotaFormato;
import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;

/**
 * Conta inexistente ou número de conta fora do formato (FR-023): {@code 404} com a mensagem fixa
 * {@code Conta não encontrada.}, pelo tratador do {@code core/}.
 */
public class ContaNaoEncontradaException extends EntidadeNaoEncontradaException {

    private static final long serialVersionUID = 1L;

    public ContaNaoEncontradaException() {
        super("Conta", null);
    }

    @Override
    public String getMessage() {
        return MensagensConta.CONTA_NAO_ENCONTRADA;
    }

    /**
     * O id da conta recebido no caminho: só dígitos ASCII, sem sinal, dentro do alcance de
     * {@code Long}, com zeros à esquerda aceitos. Fora disso, lança esta exceção, como a conta
     * inexistente.
     */
    public static Long idDaRota(String id) {
        return IdRotaFormato.interpretar(id).orElseThrow(ContaNaoEncontradaException::new);
    }
}
