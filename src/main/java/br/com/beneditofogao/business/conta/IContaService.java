package br.com.beneditofogao.business.conta;

import br.com.beneditofogao.business.sessao.SessaoAtiva;
import java.util.List;

/** Contas do administrador vistas pela seção Contas (FR-015 a FR-023). */
public interface IContaService {

    /** Todas as contas, em ordem alfabética do usuário, com a da sessão marcada como própria. */
    List<ContaDTO> listar(SessaoAtiva sessao);

    ContaDTO criar(SessaoAtiva sessao, NovaContaRequest pedido);

    void redefinirSenha(SessaoAtiva sessao, Long id, RedefinicaoSenhaRequest pedido);

    ContaDTO desativar(SessaoAtiva sessao, Long id);

    ContaDTO reativar(SessaoAtiva sessao, Long id);
}
