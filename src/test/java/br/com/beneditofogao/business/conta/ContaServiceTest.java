package br.com.beneditofogao.business.conta;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.business.conta.IContaRepository.ContaListada;
import br.com.beneditofogao.business.conta.IContaRepository.SituacaoConta;
import br.com.beneditofogao.business.sessao.ISessaoRepository;
import br.com.beneditofogao.business.sessao.SessaoAtiva;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
import br.com.beneditofogao.core.exceptions.RuleValidationException;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

/** Seção Contas sem banco: a ordem do contrato em cada ação (HU-024, FR-015 a FR-023). */
@ExtendWith(MockitoExtension.class)
class ContaServiceTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-04T13:00:00Z"), FUSO);
    private static final OffsetDateTime AGORA = OffsetDateTime.now(RELOGIO);
    private static final String RESUMO = "$2a$10$" + "r".repeat(53);
    private static final String SENHA = "senha-da-ana-1";
    private static final SessaoAtiva SESSAO = new SessaoAtiva(70L, 1L, "admin", 1000);

    @Mock IContaRepository repository;
    @Mock ISessaoRepository sessoes;
    @Mock PasswordEncoder codificador;

    private ContaService service;
    private ListAppender<ILoggingEvent> logs;

    @BeforeEach
    void preparar() {
        service = new ContaService(repository, new ContaValidation(), sessoes, codificador, RELOGIO);
        lenient().when(repository.travarTodas())
                .thenReturn(List.of(new SituacaoConta(1L, true), new SituacaoConta(2L, true),
                        new SituacaoConta(3L, false)));
        lenient().when(repository.buscarPorId(2L)).thenReturn(Optional.of(conta(2L, "yure", true)));
        lenient().when(repository.buscarPorId(3L)).thenReturn(Optional.of(conta(3L, "antiga", false)));
        lenient().when(repository.buscarPorId(1L)).thenReturn(Optional.of(conta(1L, "admin", true)));
        lenient().when(repository.listarComUltimoAcesso()).thenReturn(List.of(
                new ContaListada(1L, "admin", true, AGORA.minusHours(1)),
                new ContaListada(2L, "yure", true, null),
                new ContaListada(3L, "antiga", false, null)));
        lenient().when(codificador.encode(SENHA)).thenReturn(RESUMO);
        logs = new ListAppender<>();
        logs.start();
        ((Logger) LoggerFactory.getLogger("br.com.beneditofogao")).addAppender(logs);
    }

    @AfterEach
    void soltarLogs() {
        ((Logger) LoggerFactory.getLogger("br.com.beneditofogao")).detachAppender(logs);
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

    private static void assertCampo(String campo, String mensagem, org.junit.jupiter.api.function.Executable chamada) {
        FieldValidationException erro = assertThrows(FieldValidationException.class, chamada);
        assertEquals(campo, erro.getField());
        assertEquals(mensagem, erro.getMessage());
    }

    @Test
    void listaEmOrdemAlfabeticaDoPortuguesComEmpatePeloIdEAContaPropria() {
        when(repository.listarComUltimoAcesso()).thenReturn(List.of(
                new ContaListada(5L, "zeca", true, null),
                new ContaListada(4L, "élio", false, null),
                new ContaListada(1L, "admin", true, AGORA),
                new ContaListada(3L, "bia", true, null),
                new ContaListada(2L, "Álvaro", true, null),
                new ContaListada(6L, "eduardo", true, null)));

        List<ContaDTO> lista = service.listar(SESSAO);

        assertEquals(List.of("admin", "Álvaro", "bia", "eduardo", "élio", "zeca"),
                lista.stream().map(ContaDTO::usuario).toList());
        assertEquals(new ContaDTO(1L, "admin", true, AGORA, true), lista.get(0));
        assertEquals(1, lista.stream().filter(ContaDTO::propria).count());
        assertFalse(lista.get(4).ativa());
    }

    @Test
    void criarSegueAOrdemDoContrato() {
        when(repository.inserir(any())).thenReturn(9L);

        ContaDTO criada = service.criar(SESSAO, new NovaContaRequest("  Ana ", SENHA, SENHA));

        assertEquals(new ContaDTO(9L, "ana", true, null, false), criada);
        InOrder ordem = inOrder(repository, codificador);
        ordem.verify(repository).travarTodas();
        ordem.verify(repository).buscarPorUsuario("ana");
        ordem.verify(codificador).encode(SENHA);
        ArgumentCaptor<ContaModel> gravada = ArgumentCaptor.forClass(ContaModel.class);
        ordem.verify(repository).inserir(gravada.capture());
        assertEquals("ana", gravada.getValue().getUsuario());
        assertEquals(RESUMO, gravada.getValue().getSenhaResumo());
        assertEquals(true, gravada.getValue().isAtivo());
        assertEquals(List.of("Conta 9 criada pela conta 1."), mensagens());
    }

    @Test
    void criarRecusaCampoAntesDaTrava() {
        assertCampo("senha", "A senha precisa ter ao menos 8 caracteres.",
                () -> service.criar(SESSAO, new NovaContaRequest("ana", "curta", "curta")));
        verifyNoInteractions(repository, codificador);
    }

    @Test
    void criarComUsuarioEmUsoDeContaAtivaOuDesativadaERecusado() {
        when(repository.buscarPorUsuario("antiga")).thenReturn(Optional.of(conta(3L, "antiga", false)));

        assertCampo("usuario", "Este usuário já está em uso.",
                () -> service.criar(SESSAO, new NovaContaRequest("ANTIGA", SENHA, SENHA)));
        verify(repository, never()).inserir(any());
    }

    @Test
    void criarAte50ContasEARecusarA51() {
        List<SituacaoConta> quarentaENove = new ArrayList<>(LongStream.rangeClosed(1, 49)
                .mapToObj(i -> new SituacaoConta(i, true)).toList());
        when(repository.travarTodas()).thenReturn(quarentaENove);
        when(repository.inserir(any())).thenReturn(50L);
        assertEquals(50L, service.criar(SESSAO, new NovaContaRequest("quinquagesima", SENHA, SENHA)).id());

        List<SituacaoConta> cinquenta = LongStream.rangeClosed(1, 50).mapToObj(i -> new SituacaoConta(i, i < 40))
                .toList();
        when(repository.travarTodas()).thenReturn(cinquenta);
        RuleValidationException erro = assertThrows(RuleValidationException.class,
                () -> service.criar(SESSAO, new NovaContaRequest("excedente", SENHA, SENHA)));
        assertEquals("O limite de 50 contas foi atingido.", erro.getMessage());
        verify(repository, org.mockito.Mockito.times(1)).inserir(any());
    }

    @Test
    void indiceUnicoVioladoViraUsuarioEmUso() {
        when(repository.inserir(any())).thenThrow(new DuplicateKeyException("uk_conta_admin_usuario"));

        assertCampo("usuario", "Este usuário já está em uso.",
                () -> service.criar(SESSAO, new NovaContaRequest("ana", SENHA, SENHA)));
        assertEquals(List.of(), mensagens());
    }

    @Test
    void redefinirSegueAOrdemDoContratoEEncerraAsSessoesDaConta() {
        service.redefinirSenha(SESSAO, 3L, new RedefinicaoSenhaRequest(SENHA, SENHA));

        InOrder ordem = inOrder(repository, codificador, sessoes);
        ordem.verify(repository).travarTodas();
        ordem.verify(repository).buscarPorId(3L);
        ordem.verify(codificador).encode(SENHA);
        ordem.verify(repository).atualizarSenha(3L, RESUMO);
        ordem.verify(sessoes).encerrarDaConta(3L, AGORA);
        assertEquals(List.of("Senha da conta 3 redefinida pela conta 1."), mensagens());
    }

    @Test
    void redefinirRecusaCampoAntesDaTravaEContaInexistenteDepois() {
        assertCampo("confirmacao", "A confirmação precisa ser igual à senha.",
                () -> service.redefinirSenha(SESSAO, 2L, new RedefinicaoSenhaRequest(SENHA, "outra-senha")));
        verifyNoInteractions(repository);

        assertThrows(ContaNaoEncontradaException.class,
                () -> service.redefinirSenha(SESSAO, 99L, new RedefinicaoSenhaRequest(SENHA, SENHA)));
        verify(repository, never()).atualizarSenha(anyLong(), anyString());
    }

    @Test
    void propriaContaERecusadaEmRedefinirEDesativar() {
        RuleValidationException redefinir = assertThrows(RuleValidationException.class,
                () -> service.redefinirSenha(SESSAO, 1L, new RedefinicaoSenhaRequest(SENHA, SENHA)));
        RuleValidationException desativar = assertThrows(RuleValidationException.class,
                () -> service.desativar(SESSAO, 1L));

        assertEquals("Para trocar a sua senha, use Minha conta.", redefinir.getMessage());
        assertEquals("Você não pode desativar a sua própria conta.", desativar.getMessage());
        verify(repository, never()).atualizarSenha(anyLong(), anyString());
        verify(repository, never()).atualizarSituacao(anyLong(), anyBoolean());
        verifyNoInteractions(sessoes);
    }

    @Test
    void desativarGravaEEncerraAsSessoesDaConta() {
        service.desativar(SESSAO, 2L);

        InOrder ordem = inOrder(repository, sessoes);
        ordem.verify(repository).travarTodas();
        ordem.verify(repository).buscarPorId(2L);
        ordem.verify(repository).atualizarSituacao(2L, false);
        ordem.verify(sessoes).encerrarDaConta(2L, AGORA);
        assertEquals(List.of("Conta 2 desativada pela conta 1."), mensagens());
    }

    @Test
    void desativarJaDesativadaEReativarJaAtivaDevolvemAContaSemGravarNemRegistrar() {
        assertEquals(new ContaDTO(3L, "antiga", false, null, false), service.desativar(SESSAO, 3L));
        assertEquals(new ContaDTO(2L, "yure", true, null, false), service.reativar(SESSAO, 2L));
        assertEquals(new ContaDTO(1L, "admin", true, AGORA.minusHours(1), true), service.reativar(SESSAO, 1L));

        verify(repository, never()).atualizarSituacao(anyLong(), anyBoolean());
        verifyNoInteractions(sessoes);
        assertEquals(List.of(), mensagens());
    }

    @Test
    void reativarGravaSemEncerrarSessoes() {
        service.reativar(SESSAO, 3L);

        verify(repository).atualizarSituacao(3L, true);
        verifyNoInteractions(sessoes);
        assertEquals(List.of("Conta 3 reativada pela conta 1."), mensagens());
    }

    @Test
    void contaInexistenteNasAcoesDeSituacao() {
        assertThrows(ContaNaoEncontradaException.class, () -> service.desativar(SESSAO, 99L));
        assertThrows(ContaNaoEncontradaException.class, () -> service.reativar(SESSAO, 99L));
    }

    @Test
    void autorDesativadoERecusadoEmTodaAcaoDeEscrita() {
        when(repository.travarTodas()).thenReturn(List.of(new SituacaoConta(1L, false), new SituacaoConta(2L, true)));

        assertThrows(AutorDesativadoException.class,
                () -> service.criar(SESSAO, new NovaContaRequest("ana", SENHA, SENHA)));
        assertThrows(AutorDesativadoException.class,
                () -> service.redefinirSenha(SESSAO, 2L, new RedefinicaoSenhaRequest(SENHA, SENHA)));
        assertThrows(AutorDesativadoException.class, () -> service.desativar(SESSAO, 2L));
        assertThrows(AutorDesativadoException.class, () -> service.reativar(SESSAO, 2L));

        verify(repository, never()).buscarPorId(anyLong());
        verify(repository, never()).inserir(any());
        verifyNoInteractions(sessoes);
    }

    @Test
    void logsTrazemSoOsNumerosDasContas() {
        when(repository.inserir(any())).thenReturn(9L);
        service.criar(SESSAO, new NovaContaRequest("ana.secreta", SENHA, SENHA));
        service.redefinirSenha(SESSAO, 2L, new RedefinicaoSenhaRequest(SENHA, SENHA));
        service.desativar(SESSAO, 2L);
        service.reativar(SESSAO, 3L);

        assertEquals(4, mensagens().size());
        for (String mensagem : mensagens()) {
            for (String segredo : List.of("ana.secreta", "yure", "antiga", "admin", SENHA, RESUMO)) {
                assertFalse(mensagem.contains(segredo), mensagem);
            }
        }
    }

    @Test
    void acoesDeEscritaAbremTransacaoNoProprioMetodoEAListaSoLe() throws Exception {
        for (Method metodo : ContaService.class.getDeclaredMethods()) {
            if (List.of("criar", "redefinirSenha", "desativar", "reativar").contains(metodo.getName())) {
                assertFalse(metodo.getAnnotation(Transactional.class).readOnly(), metodo.getName());
            }
        }
        Method listar = ContaService.class.getMethod("listar", SessaoAtiva.class);
        assertEquals(true, listar.getAnnotation(Transactional.class).readOnly());
    }
}
