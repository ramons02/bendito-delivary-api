package br.com.beneditofogao.business.sessao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.core.exceptions.FieldValidationException;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.lang.reflect.Method;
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
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

/**
 * Serviço da sessão com o controle de tentativas sem bloqueio (HU-013, cenários 1, 2, 9,
 * 10 e 16). O bloqueio da História 3 fica em {@link SessaoServiceBloqueioTest}.
 */
@ExtendWith(MockitoExtension.class)
class SessaoServiceTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-04T13:00:00Z"), FUSO);
    private static final OffsetDateTime AGORA = OffsetDateTime.now(RELOGIO);
    /** Resumo só no formato BCrypt; o codificador é simulado. */
    private static final String RESUMO = "$2a$12$" + "b".repeat(53);
    private static final String SENHA = "Senha-Certa-1";

    @Mock ISessaoRepository repository;
    @Mock PasswordEncoder codificador;
    @Mock IControleLoginRepository controle;

    private final GeradorToken gerador = new GeradorToken();
    private SessaoService service;
    private ListAppender<ILoggingEvent> logs;

    @BeforeEach
    void preparar() {
        lenient().when(controle.travar()).thenReturn(new IControleLoginRepository.ControleLogin(0, null));
        service = new SessaoService(repository, controle, new SessaoValidation(),
                new CredencialAdministrador("admin", RESUMO), new SessaoPropriedades(null, null, null, null),
                codificador, gerador, RELOGIO);
        logs = new ListAppender<>();
        logs.start();
        ((Logger) LoggerFactory.getLogger(SessaoService.class)).addAppender(logs);
    }

    @AfterEach
    void soltarLogs() {
        ((Logger) LoggerFactory.getLogger(SessaoService.class)).detachAppender(logs);
    }

    @Test
    void entradaCorretaComUsuarioComEspacosEMaiusculasAbreSessaoDe8Horas() {
        when(codificador.matches(SENHA, RESUMO)).thenReturn(true);

        ResultadoEntrada resultado = service.entrar(new EntradaRequest("  ADMIN ", SENHA), null);

        ResultadoEntrada.Aberta aberta = assertInstanceOf(ResultadoEntrada.Aberta.class, resultado);
        assertEquals(new SessaoDTO("admin", 28800), aberta.sessao());
        ArgumentCaptor<SessaoModel> gravada = ArgumentCaptor.forClass(SessaoModel.class);
        verify(repository).inserir(gravada.capture());
        assertEquals(AGORA, gravada.getValue().getIniciadaEm());
        assertEquals(AGORA.plusHours(8), gravada.getValue().getExpiraEm());
        assertEquals(gerador.resumo(aberta.codigo()), gravada.getValue().getTokenResumo());
        assertFalse(aberta.codigo().equals(gravada.getValue().getTokenResumo()));
        verify(codificador, times(1)).matches(anyString(), anyString());
        verify(repository, never()).encerrar(anyString(), any());
    }

    @Test
    void duracaoVemDosParametros() {
        service = new SessaoService(repository, controle, new SessaoValidation(),
                new CredencialAdministrador("admin", RESUMO), new SessaoPropriedades("2", null, null, null),
                codificador, gerador, RELOGIO);
        when(codificador.matches(SENHA, RESUMO)).thenReturn(true);

        ResultadoEntrada.Aberta aberta = assertInstanceOf(ResultadoEntrada.Aberta.class,
                service.entrar(new EntradaRequest("admin", SENHA), null));

        assertEquals(7200, aberta.sessao().segundosRestantes());
    }

    @Test
    void senhaComMaiusculaTrocadaERecusada() {
        ResultadoEntrada resultado = service.entrar(new EntradaRequest("admin", "senha-Certa-1"), null);

        assertInstanceOf(ResultadoEntrada.Recusada.class, resultado);
        verify(codificador, times(1)).matches("senha-Certa-1", RESUMO);
        verify(repository, never()).inserir(any());
    }

    @Test
    void usuarioErradoConfereASenhaUmaVezEDevolveAMesmaRecusa() {
        when(codificador.matches(SENHA, RESUMO)).thenReturn(true);

        ResultadoEntrada resultado = service.entrar(new EntradaRequest("outro", SENHA), null);

        assertInstanceOf(ResultadoEntrada.Recusada.class, resultado);
        verify(codificador, times(1)).matches(SENHA, RESUMO);
        verify(codificador, times(1)).matches(anyString(), anyString());
        verify(repository, never()).inserir(any());
    }

    @Test
    void senhaErradaConfereASenhaUmaVezEDevolveAMesmaRecusa() {
        ResultadoEntrada resultado = service.entrar(new EntradaRequest("admin", "errada"), null);

        assertInstanceOf(ResultadoEntrada.Recusada.class, resultado);
        verify(codificador, times(1)).matches("errada", RESUMO);
        verify(codificador, times(1)).matches(anyString(), anyString());
    }

    @Test
    void usuarioCom61CaracteresERecusadoComAComparacaoFixa() {
        ResultadoEntrada resultado = service.entrar(new EntradaRequest("a".repeat(61), SENHA), null);

        assertInstanceOf(ResultadoEntrada.Recusada.class, resultado);
        verify(codificador, times(1)).matches(SessaoService.COMPARACAO_FIXA, RESUMO);
        verify(codificador, times(1)).matches(anyString(), anyString());
    }

    @Test
    void senhaCom73BytesERecusadaSemChamarOBcryptComOTextoLongo() {
        String longa = "s".repeat(73);
        // 37 letras de dois bytes: 74 bytes em UTF-8 com só 37 caracteres.
        String longaEmBytes = "é".repeat(37);

        assertInstanceOf(ResultadoEntrada.Recusada.class, service.entrar(new EntradaRequest("admin", longa), null));
        assertInstanceOf(ResultadoEntrada.Recusada.class,
                service.entrar(new EntradaRequest("admin", longaEmBytes), null));

        verify(codificador, never()).matches(eq(longa), anyString());
        verify(codificador, never()).matches(eq(longaEmBytes), anyString());
        verify(codificador, times(2)).matches(SessaoService.COMPARACAO_FIXA, RESUMO);
    }

    @Test
    void senhaCom72BytesEConferidaPeloBcrypt() {
        String limite = "s".repeat(72);

        service.entrar(new EntradaRequest("admin", limite), null);

        verify(codificador, times(1)).matches(limite, RESUMO);
    }

    @Test
    void campoEmBrancoNaoConfereACredencial() {
        assertThrows(FieldValidationException.class, () -> service.entrar(new EntradaRequest(" ", SENHA), null));
        assertThrows(FieldValidationException.class, () -> service.entrar(new EntradaRequest("admin", ""), null));
        verifyNoInteractions(codificador, repository, controle);
    }

    @Test
    void entradaComCookieDeSessaoAtivaEncerraAAnteriorAntesDeAbrirANova() {
        when(codificador.matches(SENHA, RESUMO)).thenReturn(true);

        service.entrar(new EntradaRequest("admin", SENHA), "codigo-anterior");

        InOrder ordem = inOrder(repository);
        ordem.verify(repository).encerrar(gerador.resumo("codigo-anterior"), AGORA);
        ordem.verify(repository).inserir(any());
    }

    @Test
    void entradaRecusadaNaoEncerraASessaoDoCookie() {
        service.entrar(new EntradaRequest("admin", "errada"), "codigo-anterior");

        verifyNoInteractions(repository);
    }

    @Test
    void confirmarDevolveOsSegundosQueFaltamSemProlongar() {
        SessaoModel sessao = new SessaoModel();
        sessao.setIniciadaEm(AGORA.minusHours(2));
        sessao.setExpiraEm(AGORA.plusHours(6).plusNanos(900_000_000));
        when(repository.buscarValidaPorResumo(gerador.resumo("codigo"), AGORA)).thenReturn(Optional.of(sessao));

        assertEquals(Optional.of(new SessaoDTO("admin", 21600)), service.confirmar("codigo"));
        verify(repository, never()).encerrar(anyString(), any());
        verify(repository, never()).inserir(any());
    }

    @Test
    void confirmarDevolveVazioParaSessaoVencidaEncerradaOuDesconhecida() {
        when(repository.buscarValidaPorResumo(anyString(), eq(AGORA))).thenReturn(Optional.empty());

        assertTrue(service.confirmar("desconhecido").isEmpty());
    }

    @Test
    void confirmarSemCodigoNaoConsultaOBanco() {
        assertTrue(service.confirmar(null).isEmpty());
        assertTrue(service.confirmar("").isEmpty());
        verifyNoInteractions(repository);
    }

    @Test
    void sairEncerraSoASessaoDoCodigo() {
        when(repository.encerrar(gerador.resumo("codigo"), AGORA)).thenReturn(1);

        service.sair("codigo");

        verify(repository, times(1)).encerrar(anyString(), any());
        verify(repository).encerrar(gerador.resumo("codigo"), AGORA);
    }

    @Test
    void sairSemCodigoEAceito() {
        service.sair(null);
        service.sair("");
        verifyNoInteractions(repository);
    }

    @Test
    void logsNaoTrazemUsuarioSenhaNemCodigo() {
        String usuarioDigitado = "UsuarioDigitadoErrado";

        service.entrar(new EntradaRequest(usuarioDigitado, "senha-que-nao-confere"), null);
        when(codificador.matches(SENHA, RESUMO)).thenReturn(true);
        ResultadoEntrada.Aberta aberta = assertInstanceOf(ResultadoEntrada.Aberta.class,
                service.entrar(new EntradaRequest("admin", SENHA), null));
        when(repository.encerrar(anyString(), any())).thenReturn(1);
        service.sair(aberta.codigo());

        List<String> mensagens = logs.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
        assertEquals(List.of("Tentativa de acesso recusada.", "Entrada do administrador.", "Saída do administrador."),
                mensagens);
        for (String mensagem : mensagens) {
            assertFalse(mensagem.contains(usuarioDigitado));
            assertFalse(mensagem.contains("senha-que-nao-confere"));
            assertFalse(mensagem.contains(SENHA));
            assertFalse(mensagem.contains(aberta.codigo()));
        }
        assertEquals("WARN", logs.list.get(0).getLevel().toString());
        assertEquals("INFO", logs.list.get(1).getLevel().toString());
    }

    @Test
    void entrarESairRodamEmTransacaoDeEscrita() throws Exception {
        Method entrar = SessaoService.class.getMethod("entrar", EntradaRequest.class, String.class);
        Method sair = SessaoService.class.getMethod("sair", String.class);
        assertFalse(entrar.getAnnotation(Transactional.class).readOnly());
        assertFalse(sair.getAnnotation(Transactional.class).readOnly());
    }

    @Test
    void outroAdministradorEntraComASuaSenhaEASessaoGuardaQuemEntrou() {
        String resumoYure = "$2b$12$" + "y".repeat(53);
        service = new SessaoService(repository, controle, new SessaoValidation(),
                new CredencialAdministrador("admin", RESUMO, "yure:" + resumoYure),
                new SessaoPropriedades(null, null, null, null), codificador, gerador, RELOGIO);
        when(codificador.matches(SENHA, resumoYure)).thenReturn(true);

        ResultadoEntrada.Aberta aberta = assertInstanceOf(ResultadoEntrada.Aberta.class,
                service.entrar(new EntradaRequest(" Yure ", SENHA), null));

        assertEquals(new SessaoDTO("yure", 28800), aberta.sessao());
        ArgumentCaptor<SessaoModel> gravada = ArgumentCaptor.forClass(SessaoModel.class);
        verify(repository).inserir(gravada.capture());
        assertEquals("yure", gravada.getValue().getUsuario());
        verify(codificador, times(1)).matches(anyString(), anyString());
        verify(codificador, never()).matches(anyString(), org.mockito.ArgumentMatchers.eq(RESUMO));
    }

    @Test
    void senhaDeUmAdministradorNaoAbreAContaDoOutro() {
        String resumoYure = "$2b$12$" + "y".repeat(53);
        service = new SessaoService(repository, controle, new SessaoValidation(),
                new CredencialAdministrador("admin", RESUMO, "yure:" + resumoYure),
                new SessaoPropriedades(null, null, null, null), codificador, gerador, RELOGIO);
        lenient().when(codificador.matches(SENHA, RESUMO)).thenReturn(true);

        assertInstanceOf(ResultadoEntrada.Recusada.class, service.entrar(new EntradaRequest("yure", SENHA), null));
        verify(codificador, times(1)).matches(SENHA, resumoYure);
        verify(repository, never()).inserir(any());
    }

    @Test
    void sessaoAnteriorSemUsuarioEhDaContaPrincipal() {
        SessaoModel antiga = new SessaoModel();
        antiga.setExpiraEm(AGORA.plusHours(1));
        when(repository.buscarValidaPorResumo(anyString(), any())).thenReturn(java.util.Optional.of(antiga));

        assertEquals(new SessaoDTO("admin", 3600), service.confirmar("codigo").orElseThrow());
    }
}
