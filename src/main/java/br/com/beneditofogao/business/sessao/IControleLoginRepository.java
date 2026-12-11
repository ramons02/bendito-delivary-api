package br.com.beneditofogao.business.sessao;

import java.time.OffsetDateTime;

/** Linha única de {@code controle_login}, com a contagem global de tentativas erradas. */
public interface IControleLoginRepository {

    /** Estado lido sob trava: falhas seguidas e o fim do bloqueio, nulo sem bloqueio. */
    record ControleLogin(int falhasSeguidas, OffsetDateTime bloqueadoAte) {
    }

    /** Lê a linha com {@code SELECT ... FOR UPDATE}; exige transação aberta. */
    ControleLogin travar();

    void atualizar(int falhasSeguidas, OffsetDateTime bloqueadoAte);
}
