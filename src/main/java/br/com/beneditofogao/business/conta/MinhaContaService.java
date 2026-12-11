package br.com.beneditofogao.business.conta;

import br.com.beneditofogao.business.sessao.ControleTentativas;
import br.com.beneditofogao.business.sessao.IControleLoginRepository;
import br.com.beneditofogao.business.sessao.IControleLoginRepository.ControleLogin;
import br.com.beneditofogao.business.sessao.ISessaoRepository;
import br.com.beneditofogao.business.sessao.SessaoAtiva;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.OptionalLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Trocar a própria senha e o próprio usuário, na ordem do contrato de contas. A transação abre
 * no método público: trava todas as contas e confere o autor ativo (FR-022), trava
 * {@code controle_login} (sempre nessa ordem, sem espera circular com a entrada), confere o
 * bloqueio e a senha atual pela mesma contagem do login (FR-012 e FR-013) e, feita a troca,
 * encerra as outras sessões da conta, mantendo a sessão em uso (FR-014). Depois de conferir a
 * senha atual, nada lança exceção: a recusa volta em {@link ResultadoMinhaConta}.
 */
@Service
public class MinhaContaService implements IMinhaContaService {

    private static final Logger log = LoggerFactory.getLogger(MinhaContaService.class);

    /** Limite do BCrypt: acima dele o codificador recusa a senha com exceção. */
    static final int SENHA_MAXIMA_BYTES = 72;
    /** Texto de tamanho válido comparado no lugar da senha atual longa demais, para gastar o mesmo tempo. */
    static final String COMPARACAO_FIXA = "comparacao-de-tempo-igual";

    private final IContaRepository repository;
    private final IContaValidation validation;
    private final IControleLoginRepository controleLogin;
    private final ControleTentativas tentativas;
    private final ISessaoRepository sessoes;
    private final PasswordEncoder codificador;
    private final Clock relogio;

    public MinhaContaService(IContaRepository repository, IContaValidation validation,
                             IControleLoginRepository controleLogin, ControleTentativas tentativas,
                             ISessaoRepository sessoes, PasswordEncoder codificador, Clock relogio) {
        this.repository = repository;
        this.validation = validation;
        this.controleLogin = controleLogin;
        this.tentativas = tentativas;
        this.sessoes = sessoes;
        this.codificador = codificador;
        this.relogio = relogio;
    }

    @Override
    @Transactional
    public ResultadoMinhaConta trocarSenha(SessaoAtiva sessao, TrocaSenhaRequest pedido) {
        validation.validarTrocaSenha(pedido);
        ContaModel conta = autorAtivo(sessao);
        OffsetDateTime agora = OffsetDateTime.now(relogio);
        Optional<ResultadoMinhaConta> recusa = conferirSenhaAtual(conta, pedido.senhaAtual(), agora);
        if (recusa.isPresent()) {
            return recusa.get();
        }
        if (pedido.senhaNova().equals(pedido.senhaAtual())) {
            return new ResultadoMinhaConta.Recusada(MensagensConta.CAMPO_SENHA_NOVA,
                    MensagensConta.SENHA_NOVA_IGUAL_A_ATUAL);
        }
        repository.atualizarSenha(conta.getId(), codificador.encode(pedido.senhaNova()));
        sessoes.encerrarOutrasDaConta(conta.getId(), sessao.sessaoId(), agora);
        log.info(MensagensConta.LOG_SENHA_TROCADA, conta.getId());
        return new ResultadoMinhaConta.Feita(conta.getUsuario());
    }

    @Override
    @Transactional
    public ResultadoMinhaConta trocarUsuario(SessaoAtiva sessao, TrocaUsuarioRequest pedido) {
        String usuario = validation.validarTrocaUsuario(pedido);
        ContaModel conta = autorAtivo(sessao);
        OffsetDateTime agora = OffsetDateTime.now(relogio);
        Optional<ResultadoMinhaConta> recusa = conferirSenhaAtual(conta, pedido.senhaAtual(), agora);
        if (recusa.isPresent()) {
            return recusa.get();
        }
        if (usuario.equals(conta.getUsuario())) {
            return new ResultadoMinhaConta.Recusada(MensagensConta.CAMPO_USUARIO,
                    MensagensConta.USUARIO_IGUAL_AO_ATUAL);
        }
        if (repository.buscarPorUsuario(usuario).isPresent()) {
            return new ResultadoMinhaConta.Recusada(MensagensConta.CAMPO_USUARIO, MensagensConta.USUARIO_EM_USO);
        }
        repository.atualizarUsuario(conta.getId(), usuario);
        sessoes.encerrarOutrasDaConta(conta.getId(), sessao.sessaoId(), agora);
        log.info(MensagensConta.LOG_USUARIO_TROCADO, conta.getId());
        return new ResultadoMinhaConta.Feita(usuario);
    }

    /** Trava todas as contas e devolve a do autor, que precisa continuar ativa. */
    private ContaModel autorAtivo(SessaoAtiva sessao) {
        boolean ativo = repository.travarTodas().stream()
                .anyMatch(s -> s.id().equals(sessao.contaId()) && s.ativa());
        if (!ativo) {
            throw new AutorDesativadoException();
        }
        return repository.buscarPorId(sessao.contaId()).orElseThrow(AutorDesativadoException::new);
    }

    /**
     * Trava {@code controle_login}, confere o bloqueio e a senha atual (o BCrypt uma única vez) e
     * zera a contagem quando ela confere. Vazio quando a senha confere.
     */
    private Optional<ResultadoMinhaConta> conferirSenhaAtual(ContaModel conta, String senhaAtual,
                                                             OffsetDateTime agora) {
        ControleLogin controle = controleLogin.travar();
        OptionalLong bloqueio = tentativas.bloqueioRestante(controle, agora);
        if (bloqueio.isPresent()) {
            return Optional.of(new ResultadoMinhaConta.Bloqueada(bloqueio.getAsLong()));
        }
        if (!senhaConfere(senhaAtual, conta.getSenhaResumo())) {
            OptionalLong inicioDoBloqueio = tentativas.registrarFalha(controle, agora);
            return Optional.of(inicioDoBloqueio.isPresent()
                    ? new ResultadoMinhaConta.Bloqueada(inicioDoBloqueio.getAsLong())
                    : new ResultadoMinhaConta.Recusada(MensagensConta.CAMPO_SENHA_ATUAL,
                            MensagensConta.SENHA_ATUAL_INCORRETA));
        }
        tentativas.zerar(controle);
        return Optional.empty();
    }

    private boolean senhaConfere(String senha, String resumo) {
        if (senha.getBytes(StandardCharsets.UTF_8).length > SENHA_MAXIMA_BYTES) {
            codificador.matches(COMPARACAO_FIXA, resumo);
            return false;
        }
        return codificador.matches(senha, resumo);
    }
}
