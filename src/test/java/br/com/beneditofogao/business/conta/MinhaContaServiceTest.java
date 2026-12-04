package br.com.beneditofogao.business.conta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.business.conta.IContaRepository.SituacaoConta;
import br.com.beneditofogao.business.sessao.ControleTentativas;
import br.com.beneditofogao.business.sessao.IControleLoginRepository;
import br.com.beneditofogao.business.sessao.IControleLoginRepository.ControleLogin;
import br.com.beneditofogao.business.sessao.ISessaoRepository;
import br.com.beneditofogao.business.sessao.SessaoAtiva;
import br.com.beneditofogao.business.sessao.SessaoPropriedades;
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
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

/** Minha conta sem banco: a ordem do contrato nas duas trocas (HU-024, FR-010 a FR-014). */
@ExtendWith(MockitoExtension.class)
class MinhaContaServiceTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-04T13:00:00Z"), FUSO);
    private static final OffsetDateTime AGORA = OffsetDateTime.now(RELOGIO);
    private static final String RESUMO = "$2a$10$" + "r".repeat(53);
    private static final String RESUMO_NOVO = "$2a$10$" + "n".repeat(53);
    private static final String ATUAL = "senha-atual-1";
    private static final String NOVA = "senha-nova-123";
    private static final SessaoAtiva SESSAO = new SessaoAtiva(70L, 7L, "teste1", 1000);

    @Mock IContaRepository repository;
    @Mock IControleLoginRepository controleLogin;
    @Mock ISessaoRepository sessoes;
    @Mock PasswordEncoder codificador;

    private MinhaContaService service;
    private ListAppender<ILoggingEvent> logs;

    @BeforeEach
    void preparar() {
        service = new MinhaContaService(repository, new ContaValidation(), controleLogin,
                new ControleTentativas(controleLogin, new SessaoPropriedades(null, null, null, null)), sessoes,
                codificador, RELOGIO);
        lenient().when(repository.travarTodas())
                .thenReturn(List.of(new SituacaoConta(1L, true), new SituacaoConta(7L, true)));
        lenient().when(repository.buscarPorId(7L)).thenReturn(Optional.of(conta(7L, "teste1", true)));
        lenient().when(controleLogin.travar()).thenReturn(new ControleLogin(0, null));
        lenient().when(codificador.encode(NOVA)).thenReturn(RESUMO_NOVO);
        logs = new ListAppender<>();
        logs.start();
        logDaAplicacao().addAppender(logs);
    }

    @AfterEach
    void soltarLogs() {
        logDaAplicacao().detachAppender(logs);
    }

    private static Logger logDaAplicacao() {
        return (Logger) LoggerFactory.getLogger("br.com.beneditofogao");
    }

    private static ContaModel conta(Long id, String usuario, boolean ativa) {
        ContaModel conta = new ContaModel();
        conta.setId(id);
        conta.setUsuario(usuario);
        conta.setSenhaResumo(RESUMO);
        conta.setAtivo(ativa);
        return conta;
    }

    private List<String> mensagens() {
        return logs.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
    }

    @Test
    void trocaDeSenhaSegueAOrdemDoContrato() {
        when(codificador.matches(ATUAL, RESUMO)).thenReturn(true);

        assertEquals(new ResultadoMinhaConta.Feita("teste1"),
                service.trocarSenha(SESSAO, new TrocaSenhaRequest(ATUAL, NOVA, NOVA)));

        InOrder ordem = inOrder(repository, controleLogin, codificador, sessoes);
        ordem.verify(repository).travarTodas();
        ordem.verify(controleLogin).travar();
        ordem.verify(codificador).matches(ATUAL, RESUMO);
        ordem.verify(controleLogin).atualizar(0, null);
        ordem.verify(codificador).encode(NOVA);
        ordem.verify(repository).atualizarSenha(7L, RESUMO_NOVO);
        ordem.verify(sessoes).encerrarOutrasDaConta(7L, 70L, AGORA);
        assertEquals(List.of("Senha da conta 7 trocada."), mensagens());
    }

    @Test
    void trocaDeUsuarioSegueAOrdemDoContrato() {
        when(codificador.matches(ATUAL, RESUMO)).thenReturn(true);

        assertEquals(new ResultadoMinhaConta.Feita("teste.um"),
                service.trocarUsuario(SESSAO, new TrocaUsuarioRequest(ATUAL, "  Teste.Um ")));

        InOrder ordem = inOrder(repository, controleLogin, codificador, sessoes);
        ordem.verify(repository).travarTodas();
        ordem.verify(controleLogin).travar();
        ordem.verify(codificador).matches(ATUAL, RESUMO);
        ordem.verify(controleLogin).atualizar(0, null);
        ordem.verify(repository).buscarPorUsuario("teste.um");
        ordem.verify(repository).atualizarUsuario(7L, "teste.um");
        ordem.verify(sessoes).encerrarOutrasDaConta(7L, 70L, AGORA);
        assertEquals(List.of("Usuário da conta 7 trocado."), mensagens());
    }

    @Test
    void campoRecusadoNaoTravaNemConfereNada() {
        assertThrows(FieldValidationException.class,
                () -> service.trocarSenha(SESSAO, new TrocaSenhaRequest(ATUAL, "curta", "curta")));
        assertThrows(FieldValidationException.class,
                () -> service.trocarUsuario(SESSAO, new TrocaUsuarioRequest("", "ana")));

        verifyNoInteractions(repository, controleLogin, codificador, sessoes);
    }

    @Test
    void senhaAtualErradaDevolveRecusaERegistraAFalha() {
        when(controleLogin.travar()).thenReturn(new ControleLogin(2, null));

        assertEquals(new ResultadoMinhaConta.Recusada("senhaAtual", "Senha atual incorreta."),
                service.trocarSenha(SESSAO, new TrocaSenhaRequest("errada", NOVA, NOVA)));

        verify(controleLogin).atualizar(3, null);
        verify(codificador, times(1)).matches("errada", RESUMO);
        verify(repository, never()).atualizarSenha(anyLong(), anyString());
        verifyNoInteractions(sessoes);
        assertEquals(List.of("Tentativa de acesso recusada."), mensagens());
    }

    @Test
    void quintaErradaSeguidaDevolveOBloqueio() {
        when(controleLogin.travar()).thenReturn(new ControleLogin(4, null));

        assertEquals(new ResultadoMinhaConta.Bloqueada(30),
                service.trocarUsuario(SESSAO, new TrocaUsuarioRequest("errada", "outro")));

        verify(controleLogin).atualizar(0, AGORA.plusSeconds(30));
        verify(repository, never()).atualizarUsuario(anyLong(), anyString());
        assertEquals(List.of("Tentativa de acesso recusada.", "Login bloqueado por 30 segundos."), mensagens());
    }

    @Test
    void duranteOBloqueioNaoChamaOBcryptNemGrava() {
        when(controleLogin.travar()).thenReturn(new ControleLogin(0, AGORA.plusSeconds(12).plusNanos(1)));

        assertEquals(new ResultadoMinhaConta.Bloqueada(13),
                service.trocarSenha(SESSAO, new TrocaSenhaRequest(ATUAL, NOVA, NOVA)));

        verify(codificador, never()).matches(anyString(), anyString());
        verify(controleLogin, never()).atualizar(org.mockito.ArgumentMatchers.anyInt(), any());
        verifyNoInteractions(sessoes);
    }

    @Test
    void senhaAtualCertaZeraAContagem() {
        when(controleLogin.travar()).thenReturn(new ControleLogin(3, AGORA.minusSeconds(40)));
        when(codificador.matches(ATUAL, RESUMO)).thenReturn(true);

        service.trocarSenha(SESSAO, new TrocaSenhaRequest(ATUAL, NOVA, NOVA));

        verify(controleLogin).atualizar(0, AGORA.minusSeconds(40));
    }

    @Test
    void senhaNovaIgualAAtualERecusadaDepoisDeZerar() {
        when(codificador.matches(ATUAL + "-x", RESUMO)).thenReturn(true);
        String igual = ATUAL + "-x";

        assertEquals(new ResultadoMinhaConta.Recusada("senhaNova", "A senha nova precisa ser diferente da atual."),
                service.trocarSenha(SESSAO, new TrocaSenhaRequest(igual, igual, igual)));

        verify(controleLogin).atualizar(0, null);
        verify(repository, never()).atualizarSenha(anyLong(), anyString());
        verifyNoInteractions(sessoes);
    }

    @Test
    void usuarioIgualAoAtualSemDiferencaDeMaiusculasERecusado() {
        when(codificador.matches(ATUAL, RESUMO)).thenReturn(true);

        assertEquals(new ResultadoMinhaConta.Recusada("usuario", "Informe um usuário diferente do atual."),
                service.trocarUsuario(SESSAO, new TrocaUsuarioRequest(ATUAL, " TESTE1 ")));

        verify(controleLogin).atualizar(0, null);
        verify(repository, never()).atualizarUsuario(anyLong(), anyString());
    }

    @Test
    void usuarioDeOutraContaAtivaOuDesativadaEstaEmUso() {
        when(codificador.matches(ATUAL, RESUMO)).thenReturn(true);
        when(repository.buscarPorUsuario("caixa")).thenReturn(Optional.of(conta(2L, "caixa", true)));
        when(repository.buscarPorUsuario("antiga")).thenReturn(Optional.of(conta(3L, "antiga", false)));
        ResultadoMinhaConta emUso = new ResultadoMinhaConta.Recusada("usuario", "Este usuário já está em uso.");

        assertEquals(emUso, service.trocarUsuario(SESSAO, new TrocaUsuarioRequest(ATUAL, "caixa")));
        assertEquals(emUso, service.trocarUsuario(SESSAO, new TrocaUsuarioRequest(ATUAL, "Antiga")));

        verify(repository, never()).atualizarUsuario(anyLong(), anyString());
        verifyNoInteractions(sessoes);
    }

    @Test
    void autorDesativadoLancaAntesDoControleDeTentativas() {
        when(repository.travarTodas()).thenReturn(List.of(new SituacaoConta(1L, true), new SituacaoConta(7L, false)));

        assertThrows(AutorDesativadoException.class,
                () -> service.trocarSenha(SESSAO, new TrocaSenhaRequest(ATUAL, NOVA, NOVA)));
        assertThrows(AutorDesativadoException.class,
                () -> service.trocarUsuario(SESSAO, new TrocaUsuarioRequest(ATUAL, "outro")));

        verifyNoInteractions(controleLogin, codificador, sessoes);
    }

    @Test
    void senhaAtualLongaDemaisEContadaComoErradaSemPassarAoBcrypt() {
        String longa = "s".repeat(73);

        assertEquals(new ResultadoMinhaConta.Recusada("senhaAtual", "Senha atual incorreta."),
                service.trocarSenha(SESSAO, new TrocaSenhaRequest(longa, NOVA, NOVA)));

        verify(codificador, never()).matches(org.mockito.ArgumentMatchers.eq(longa), anyString());
        verify(codificador).matches(MinhaContaService.COMPARACAO_FIXA, RESUMO);
        verify(controleLogin).atualizar(1, null);
    }

    @Test
    void nenhumLogTrazUsuarioOuSenha() {
        when(codificador.matches(ATUAL, RESUMO)).thenReturn(true);
        service.trocarUsuario(SESSAO, new TrocaUsuarioRequest(ATUAL, "usuario.novo"));
        service.trocarSenha(SESSAO, new TrocaSenhaRequest(ATUAL, NOVA, NOVA));
        service.trocarSenha(SESSAO, new TrocaSenhaRequest("senha-errada", NOVA, NOVA));

        for (String mensagem : mensagens()) {
            for (String segredo : List.of("usuario.novo", "teste1", ATUAL, NOVA, "senha-errada", RESUMO)) {
                assertFalse(mensagem.contains(segredo), mensagem);
            }
        }
        assertEquals(3, mensagens().size());
    }

    @Test
    void asDuasTrocasRodamEmTransacaoDeEscritaNoProprioMetodo() throws Exception {
        Method senha = MinhaContaService.class.getMethod("trocarSenha", SessaoAtiva.class, TrocaSenhaRequest.class);
        Method usuario = MinhaContaService.class.getMethod("trocarUsuario", SessaoAtiva.class,
                TrocaUsuarioRequest.class);
        assertFalse(senha.getAnnotation(Transactional.class).readOnly());
        assertFalse(usuario.getAnnotation(Transactional.class).readOnly());
    }
}
