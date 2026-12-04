package br.com.beneditofogao.business.conta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Semeadura das contas iniciais na subida (HU-024, FR-002 e FR-003, cenários 1 e 2). */
@ExtendWith(MockitoExtension.class)
class SemeadorContasIniciaisTest {

    private static final String RESUMO = "$2a$12$" + "a".repeat(53);
    private static final String RESUMO_CAIXA = "$2b$12$" + "c".repeat(53);

    @Mock JdbcTemplate jdbc;
    @Mock IContaRepository repository;
    @Mock ContasIniciais contasIniciais;

    private final PlatformTransactionManager gerenciador = mock(PlatformTransactionManager.class);
    private SemeadorContasIniciais semeador;
    private ListAppender<ILoggingEvent> logs;

    @BeforeEach
    void preparar() {
        semeador = new SemeadorContasIniciais(jdbc, new TransactionTemplate(gerenciador), repository, contasIniciais);
        logs = new ListAppender<>();
        logs.start();
        ((Logger) LoggerFactory.getLogger(SemeadorContasIniciais.class)).addAppender(logs);
    }

    @AfterEach
    void soltarLogs() {
        ((Logger) LoggerFactory.getLogger(SemeadorContasIniciais.class)).detachAppender(logs);
    }

    @Test
    void bancoVazioInsereAPrincipalEAsExtrasAtivasNaOrdem() {
        when(repository.contar()).thenReturn(0L);
        when(contasIniciais.ler()).thenReturn(List.of(new ContasIniciais.Conta("admin", RESUMO),
                new ContasIniciais.Conta("caixa", RESUMO_CAIXA)));

        semeador.afterPropertiesSet();

        InOrder ordem = inOrder(jdbc, repository, contasIniciais);
        ordem.verify(jdbc).execute("LOCK TABLE conta_admin IN EXCLUSIVE MODE");
        ordem.verify(repository).contar();
        ordem.verify(contasIniciais).ler();
        ArgumentCaptor<ContaModel> inseridas = ArgumentCaptor.forClass(ContaModel.class);
        ordem.verify(repository, org.mockito.Mockito.times(2)).inserir(inseridas.capture());
        assertEquals(List.of("admin", "caixa"), inseridas.getAllValues().stream().map(ContaModel::getUsuario).toList());
        assertEquals(List.of(RESUMO, RESUMO_CAIXA),
                inseridas.getAllValues().stream().map(ContaModel::getSenhaResumo).toList());
        assertTrue(inseridas.getAllValues().stream().allMatch(ContaModel::isAtivo));
        verify(gerenciador).commit(any());
        assertEquals(List.of("Contas iniciais criadas a partir do ambiente: 2."),
                logs.list.stream().map(ILoggingEvent::getFormattedMessage).toList());
    }

    @Test
    void bancoComContasNaoLeAsVariaveisNemInsere() {
        when(repository.contar()).thenReturn(3L);

        semeador.afterPropertiesSet();

        verify(contasIniciais, never()).ler();
        verify(repository, never()).inserir(any());
        assertTrue(logs.list.isEmpty());
    }

    @Test
    void erroNaLeituraDasVariaveisSobeSemInserirNada() {
        when(repository.contar()).thenReturn(0L);
        IllegalStateException erro = new IllegalStateException("A variável ADMIN_USUARIO não está configurada.");
        when(contasIniciais.ler()).thenThrow(erro);

        assertSame(erro, assertThrows(IllegalStateException.class, semeador::afterPropertiesSet));

        verify(repository, never()).inserir(any());
        verify(gerenciador).rollback(any());
        verify(gerenciador, never()).commit(any());
    }

    @Test
    void logNaoTrazUsuarioNemResumo() {
        when(repository.contar()).thenReturn(0L);
        when(contasIniciais.ler()).thenReturn(List.of(new ContasIniciais.Conta("admin", RESUMO)));

        semeador.afterPropertiesSet();

        for (ILoggingEvent evento : logs.list) {
            assertFalse(evento.getFormattedMessage().contains("admin"));
            assertFalse(evento.getFormattedMessage().contains(RESUMO));
        }
        assertEquals(1, logs.list.size());
    }
}
