package br.com.beneditofogao.business.sessao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import br.com.beneditofogao.business.sessao.IControleLoginRepository.ControleLogin;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.OptionalLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;

/** Regra das tentativas erradas, compartilhada pela entrada e por Minha conta (HU-024, FR-012 e FR-013). */
@ExtendWith(MockitoExtension.class)
class ControleTentativasTest {

    private static final OffsetDateTime AGORA = OffsetDateTime.of(2026, 12, 4, 10, 0, 0, 0, ZoneOffset.ofHours(-3));

    @Mock IControleLoginRepository controleLogin;

    private ControleTentativas tentativas;
    private ListAppender<ILoggingEvent> logs;

    @BeforeEach
    void preparar() {
        tentativas = new ControleTentativas(controleLogin, new SessaoPropriedades(null, null, null, null));
        logs = new ListAppender<>();
        logs.start();
        ((Logger) LoggerFactory.getLogger(SessaoService.class)).addAppender(logs);
    }

    @AfterEach
    void soltarLogs() {
        ((Logger) LoggerFactory.getLogger(SessaoService.class)).detachAppender(logs);
    }

    private List<String> mensagens() {
        return logs.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
    }

    @Test
    void quatroErrosSomamAContagemSemBloquear() {
        for (int falhas = 0; falhas < 4; falhas++) {
            assertEquals(OptionalLong.empty(), tentativas.registrarFalha(new ControleLogin(falhas, null), AGORA));
            verify(controleLogin).atualizar(falhas + 1, null);
        }
        assertEquals(List.of("Tentativa de acesso recusada.", "Tentativa de acesso recusada.",
                "Tentativa de acesso recusada.", "Tentativa de acesso recusada."), mensagens());
    }

    @Test
    void quintoErroZeraEBloqueiaPor30Segundos() {
        assertEquals(OptionalLong.of(30), tentativas.registrarFalha(new ControleLogin(4, null), AGORA));

        verify(controleLogin).atualizar(0, AGORA.plusSeconds(30));
        assertEquals(List.of("Tentativa de acesso recusada.", "Login bloqueado por 30 segundos."), mensagens());
        assertEquals("WARN", logs.list.get(1).getLevel().toString());
    }

    @Test
    void bloqueioEmCursoNaoGravaNemEstende() {
        ControleLogin bloqueado = new ControleLogin(0, AGORA.plusSeconds(12).plusNanos(300_000_000));

        assertEquals(OptionalLong.of(13), tentativas.bloqueioRestante(bloqueado, AGORA));
        assertEquals(OptionalLong.of(13), tentativas.bloqueioRestante(bloqueado, AGORA));

        verifyNoInteractions(controleLogin);
        verify(controleLogin, never()).atualizar(anyInt(), any());
    }

    @Test
    void restanteEArredondadoParaCimaComNoMinimo1() {
        assertEquals(OptionalLong.of(29), tentativas.bloqueioRestante(new ControleLogin(0, AGORA.plusSeconds(29)), AGORA));
        assertEquals(OptionalLong.of(1), tentativas.bloqueioRestante(new ControleLogin(0, AGORA.plusNanos(1)), AGORA));
        assertEquals(OptionalLong.of(1),
                tentativas.bloqueioRestante(new ControleLogin(0, AGORA.plusNanos(999_999_999)), AGORA));
    }

    @Test
    void semBloqueioOuComOFimJaPassadoNaoHaRestante() {
        assertEquals(OptionalLong.empty(), tentativas.bloqueioRestante(new ControleLogin(2, null), AGORA));
        assertEquals(OptionalLong.empty(), tentativas.bloqueioRestante(new ControleLogin(0, AGORA), AGORA));
        assertEquals(OptionalLong.empty(),
                tentativas.bloqueioRestante(new ControleLogin(0, AGORA.minusSeconds(1)), AGORA));
    }

    @Test
    void zerarGravaZeroSemMexerNoFimDoBloqueio() {
        tentativas.zerar(new ControleLogin(3, null));
        tentativas.zerar(new ControleLogin(1, AGORA.minusSeconds(5)));

        verify(controleLogin).atualizar(0, null);
        verify(controleLogin).atualizar(0, AGORA.minusSeconds(5));
    }

    @Test
    void primeiroErroDepoisDoBloqueioGrava1EOsLimitesVemDosParametros() {
        tentativas.registrarFalha(new ControleLogin(0, AGORA.minusSeconds(1)), AGORA);
        verify(controleLogin).atualizar(1, AGORA.minusSeconds(1));

        tentativas = new ControleTentativas(controleLogin, new SessaoPropriedades(null, "3", "60", null));
        assertEquals(OptionalLong.empty(), tentativas.registrarFalha(new ControleLogin(1, null), AGORA));
        assertEquals(OptionalLong.of(60), tentativas.registrarFalha(new ControleLogin(2, null), AGORA));
        verify(controleLogin).atualizar(0, AGORA.plusSeconds(60));
    }
}
