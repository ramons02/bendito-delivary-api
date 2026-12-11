package br.com.beneditofogao.business.sessao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.business.sessao.IControleLoginRepository.ControleLogin;
import br.com.beneditofogao.business.conta.IContaRepository;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Bloqueio do login depois de 5 tentativas erradas seguidas (HU-013, História 3). */
@ExtendWith(MockitoExtension.class)
class SessaoServiceBloqueioTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-04T13:00:00Z"), FUSO);
    private static final OffsetDateTime AGORA = OffsetDateTime.now(RELOGIO);
    /** Resumo só no formato BCrypt; o codificador é simulado. */
    private static final String RESUMO = "$2a$12$" + "b".repeat(53);
    private static final String SENHA = "Senha-Certa-1";
    private static final EntradaRequest ERRADA = new EntradaRequest("admin", "errada");
    private static final EntradaRequest CERTA = new EntradaRequest("admin", SENHA);
    private static final String RESUMO_FICTICIO = "$2a$10$" + "f".repeat(53);

    @Mock ISessaoRepository repository;
    @Mock IControleLoginRepository controle;
    @Mock PasswordEncoder codificador;
    @Mock IContaRepository contas;

    private SessaoService service;
    private ListAppender<ILoggingEvent> logs;

    @BeforeEach
    void preparar() {
        lenient().when(codificador.encode(anyString())).thenReturn(RESUMO_FICTICIO);
        lenient().when(contas.buscarPorUsuario("admin"))
                .thenReturn(Optional.of(SessaoServiceTest.conta(1L, "admin", RESUMO, true)));
        service = servicoCom(new SessaoPropriedades(null, null, null, null));
        logs = new ListAppender<>();
        logs.start();
        logDoModulo().addAppender(logs);
    }

    @AfterEach
    void soltarLogs() {
        logDoModulo().detachAppender(logs);
    }

    /** Log do módulo da sessão: o serviço e o controle de tentativas. */
    private static Logger logDoModulo() {
        return (Logger) LoggerFactory.getLogger(SessaoService.class.getPackageName());
    }

    private SessaoService servicoCom(SessaoPropriedades propriedades) {
        return new SessaoService(repository, controle, new SessaoValidation(), contas,
                new ControleTentativas(controle, propriedades), propriedades, codificador, new GeradorToken(),
                RELOGIO);
    }

    private List<String> mensagensDeLog() {
        return logs.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
    }

    @Test
    void quatroErrosGravamDe1A4EDevolvemRecusaDeCredencial() {
        when(controle.travar()).thenReturn(new ControleLogin(0, null), new ControleLogin(1, null),
                new ControleLogin(2, null), new ControleLogin(3, null));

        for (int i = 0; i < 4; i++) {
            assertInstanceOf(ResultadoEntrada.Recusada.class, service.entrar(ERRADA, null));
        }

        InOrder ordem = inOrder(controle);
        for (int falhas = 1; falhas <= 4; falhas++) {
            ordem.verify(controle).travar();
            ordem.verify(controle).atualizar(falhas, null);
        }
        verify(codificador, times(4)).matches("errada", RESUMO);
        verifyNoInteractions(repository);
    }

    @Test
    void quintaErradaGravaZeroEBloqueia30SegundosELogaOInicioDoBloqueio() {
        when(controle.travar()).thenReturn(new ControleLogin(4, null));

        ResultadoEntrada resultado = service.entrar(ERRADA, null);

        assertEquals(new ResultadoEntrada.Bloqueada(30), resultado);
        verify(controle).atualizar(0, AGORA.plusSeconds(30));
        verify(codificador, times(1)).matches("errada", RESUMO);
        verifyNoInteractions(repository);
        assertEquals(List.of("Tentativa de acesso recusada.", "Login bloqueado por 30 segundos."), mensagensDeLog());
        assertEquals("WARN", logs.list.get(1).getLevel().toString());
    }

    @Test
    void tentativaDuranteOBloqueioNaoConfereASenhaNemGravaEDevolveOQueFalta() {
        when(controle.travar()).thenReturn(new ControleLogin(0, AGORA.plusSeconds(12).plusNanos(300_000_000)));

        ResultadoEntrada resultado = service.entrar(CERTA, "codigo-anterior");

        assertEquals(new ResultadoEntrada.Bloqueada(13), resultado);
        verify(codificador, never()).matches(anyString(), anyString());
        verify(controle, never()).atualizar(anyInt(), any());
        verifyNoInteractions(repository);
        assertEquals(List.of(), mensagensDeLog());
    }

    @Test
    void segundosQueFaltamSaoArredondadosParaCimaComNoMinimo1() {
        when(controle.travar()).thenReturn(new ControleLogin(0, AGORA.plusSeconds(29)),
                new ControleLogin(0, AGORA.plusNanos(1)), new ControleLogin(0, AGORA.plusNanos(999_999_999)));

        assertEquals(new ResultadoEntrada.Bloqueada(29), service.entrar(ERRADA, null));
        assertEquals(new ResultadoEntrada.Bloqueada(1), service.entrar(ERRADA, null));
        assertEquals(new ResultadoEntrada.Bloqueada(1), service.entrar(ERRADA, null));
        verify(controle, never()).atualizar(anyInt(), any());
    }

    @Test
    void acertoGravaZero() {
        when(codificador.matches(SENHA, RESUMO)).thenReturn(true);
        when(controle.travar()).thenReturn(new ControleLogin(3, null));

        assertInstanceOf(ResultadoEntrada.Aberta.class, service.entrar(CERTA, null));

        verify(controle).atualizar(0, null);
        verify(repository).inserir(any());
    }

    @Test
    void depoisDoBloqueioOPrimeiroErroGrava1() {
        OffsetDateTime fimPassado = AGORA.minusSeconds(1);
        when(controle.travar()).thenReturn(new ControleLogin(0, fimPassado));

        assertInstanceOf(ResultadoEntrada.Recusada.class, service.entrar(ERRADA, null));

        verify(controle).atualizar(1, fimPassado);
        verify(codificador, times(1)).matches("errada", RESUMO);
    }

    @Test
    void fimDoBloqueioIgualAAgoraJaLibera() {
        when(codificador.matches(SENHA, RESUMO)).thenReturn(true);
        when(controle.travar()).thenReturn(new ControleLogin(0, AGORA));

        assertInstanceOf(ResultadoEntrada.Aberta.class, service.entrar(CERTA, null));

        verify(controle).atualizar(0, AGORA);
    }

    @Test
    void campoEmBrancoNaoTravaNemGravaOControle() {
        assertThrows(FieldValidationException.class, () -> service.entrar(new EntradaRequest(" ", SENHA), null));
        assertThrows(FieldValidationException.class, () -> service.entrar(new EntradaRequest("admin", ""), null));

        verify(codificador, never()).matches(anyString(), anyString());
        verifyNoInteractions(controle, repository, contas);
    }

    @Test
    void controleETravadoAntesDeConferirACredencial() {
        when(controle.travar()).thenReturn(new ControleLogin(0, null));

        service.entrar(ERRADA, null);

        InOrder ordem = inOrder(controle, codificador);
        ordem.verify(controle).travar();
        ordem.verify(codificador).matches("errada", RESUMO);
        ordem.verify(controle).atualizar(1, null);
    }

    @Test
    void limitesVemDosParametros() {
        service = servicoCom(new SessaoPropriedades(null, "3", "60", null));
        when(controle.travar()).thenReturn(new ControleLogin(1, null), new ControleLogin(2, null));

        assertInstanceOf(ResultadoEntrada.Recusada.class, service.entrar(ERRADA, null));
        assertEquals(new ResultadoEntrada.Bloqueada(60), service.entrar(ERRADA, null));

        verify(controle).atualizar(2, null);
        verify(controle).atualizar(0, AGORA.plusSeconds(60));
        assertEquals("Login bloqueado por 60 segundos.", mensagensDeLog().get(mensagensDeLog().size() - 1));
    }
}
