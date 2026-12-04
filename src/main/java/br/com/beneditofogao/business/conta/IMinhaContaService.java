package br.com.beneditofogao.business.conta;

import br.com.beneditofogao.business.sessao.SessaoAtiva;

/** Trocas da própria conta, a da sessão em uso (FR-010 a FR-014). */
public interface IMinhaContaService {

    ResultadoMinhaConta trocarSenha(SessaoAtiva sessao, TrocaSenhaRequest pedido);

    ResultadoMinhaConta trocarUsuario(SessaoAtiva sessao, TrocaUsuarioRequest pedido);
}
