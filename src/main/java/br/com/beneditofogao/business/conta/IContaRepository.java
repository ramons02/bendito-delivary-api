package br.com.beneditofogao.business.conta;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** Contas do administrador em {@code conta_admin}. Nenhuma conta é apagada. */
public interface IContaRepository {

    /** Situação de uma conta lida sob trava. */
    record SituacaoConta(Long id, boolean ativa) {
    }

    /** Conta da lista, com o início da sessão mais recente dela, nulo se nunca entrou. */
    record ContaListada(Long id, String usuario, boolean ativa, OffsetDateTime ultimoAcesso) {
    }

    /** Quantas contas existem, ativas e desativadas. */
    long contar();

    /** Grava a conta e devolve o identificador gerado. */
    Long inserir(ContaModel conta);

    /** A conta do usuário já aparado e em minúsculas, ativa ou desativada. */
    Optional<ContaModel> buscarPorUsuario(String usuario);

    /** A conta do identificador, ativa ou desativada. */
    Optional<ContaModel> buscarPorId(Long id);

    /**
     * Trava todas as linhas de {@code conta_admin} ({@code SELECT ... FOR UPDATE}, em ordem de
     * id) e devolve a situação de cada uma. Exige transação aberta.
     */
    List<SituacaoConta> travarTodas();

    /** Todas as contas com o último acesso no fuso do restaurante, sem ordem definida. */
    List<ContaListada> listarComUltimoAcesso();

    void atualizarSenha(Long id, String senhaResumo);

    void atualizarUsuario(Long id, String usuario);

    void atualizarSituacao(Long id, boolean ativa);
}
