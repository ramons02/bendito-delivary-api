package br.com.beneditofogao.business.sessao;

import java.time.OffsetDateTime;
import java.util.Optional;

public interface ISessaoRepository {

    /** Grava a sessão nova e devolve o identificador gerado. */
    Long inserir(SessaoModel sessao);

    /** A sessão do resumo, se não estiver encerrada e {@code expira_em} for depois de {@code agora}. */
    Optional<SessaoModel> buscarValidaPorResumo(String resumo, OffsetDateTime agora);

    /**
     * Grava {@code encerrada_em} na sessão do resumo, só se ela ainda não estiver
     * encerrada nem vencida. Nenhuma linha é apagada. Devolve quantas foram encerradas.
     */
    int encerrar(String resumo, OffsetDateTime agora);
}
