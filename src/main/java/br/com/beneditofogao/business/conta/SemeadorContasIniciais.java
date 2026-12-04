package br.com.beneditofogao.business.conta;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Cria as contas iniciais na subida, antes de o servidor aceitar pedidos (FR-002 e FR-003).
 * Roda na criação do contexto, depois do Flyway, porque depende do {@code JdbcTemplate}. Numa
 * transação, trava {@code conta_admin} (duas instâncias subindo juntas não criam em dobro) e,
 * só com a tabela vazia, lê e valida as variáveis e insere as contas ativas. Com uma ou mais
 * contas, as variáveis não são lidas. Erro de validação impede a subida.
 */
@Component
public class SemeadorContasIniciais implements InitializingBean {

    private static final Logger log = LoggerFactory.getLogger(SemeadorContasIniciais.class);

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transacao;
    private final IContaRepository repository;
    private final ContasIniciais contasIniciais;

    public SemeadorContasIniciais(JdbcTemplate jdbc, TransactionTemplate transacao, IContaRepository repository,
                                  ContasIniciais contasIniciais) {
        this.jdbc = jdbc;
        this.transacao = transacao;
        this.repository = repository;
        this.contasIniciais = contasIniciais;
    }

    @Override
    public void afterPropertiesSet() {
        transacao.executeWithoutResult(estado -> semear());
    }

    private void semear() {
        jdbc.execute("LOCK TABLE conta_admin IN EXCLUSIVE MODE");
        if (repository.contar() > 0) {
            return;
        }
        int criadas = 0;
        for (ContasIniciais.Conta inicial : contasIniciais.ler()) {
            ContaModel conta = new ContaModel();
            conta.setUsuario(inicial.usuario());
            conta.setSenhaResumo(inicial.senhaResumo());
            conta.setAtivo(true);
            repository.inserir(conta);
            criadas++;
        }
        log.info(MensagensConta.LOG_CONTAS_INICIAIS, criadas);
    }
}
