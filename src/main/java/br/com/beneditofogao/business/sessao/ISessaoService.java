package br.com.beneditofogao.business.sessao;

import java.util.Optional;

public interface ISessaoService {

    /**
     * Confere os campos e a credencial e, se conferem, abre uma sessão nova,
     * encerrando antes a sessão ativa do {@code codigoAtual}, se houver.
     */
    ResultadoEntrada entrar(EntradaRequest entrada, String codigoAtual);

    /** A sessão válida do código, sem prolongá-la; vazio sem código ou com sessão vencida ou encerrada. */
    Optional<SessaoDTO> confirmar(String codigo);

    /** Encerra a sessão ativa do código, se houver. Aceita código ausente. */
    void sair(String codigo);
}
