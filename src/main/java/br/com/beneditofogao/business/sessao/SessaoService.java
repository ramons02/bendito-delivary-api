package br.com.beneditofogao.business.sessao;

import br.com.beneditofogao.business.conta.ContaModel;
import br.com.beneditofogao.business.conta.IContaRepository;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Entrada, confirmação e saída do administrador. As contas vêm de {@code conta_admin}
 * (HU-024). A senha é conferida pelo BCrypt uma única vez por tentativa, mesmo com o usuário
 * errado ou a conta desativada, contra um resumo fictício gerado na subida, para o tempo de
 * resposta não revelar o que falhou nem a situação da conta.
 *
 * <p>As tentativas erradas seguidas são contadas na linha única de {@code controle_login},
 * global para a instalação, pelas regras do {@link ControleTentativas}. A linha é lida sob
 * trava na mesma transação da entrada, para que tentativas simultâneas contem uma vez cada uma.
 */
@Service
public class SessaoService implements ISessaoService {

    private static final Logger log = LoggerFactory.getLogger(SessaoService.class);

    /** Limite do BCrypt: acima dele o codificador recusa a senha com exceção. */
    static final int SENHA_MAXIMA_BYTES = 72;
    /** Limite do usuário da conta, em caracteres depois de aparar. */
    static final int USUARIO_MAXIMO = 60;
    /** Texto de tamanho válido comparado no lugar da senha longa demais, para gastar o mesmo tempo. */
    static final String COMPARACAO_FIXA = "comparacao-de-tempo-igual";

    private final ISessaoRepository repository;
    private final IControleLoginRepository controleLogin;
    private final ISessaoValidation validation;
    private final IContaRepository contas;
    private final ControleTentativas tentativas;
    private final SessaoPropriedades propriedades;
    private final PasswordEncoder codificador;
    private final GeradorToken gerador;
    private final Clock relogio;
    /** Resumo de um texto aleatório, que nenhuma senha confere, usado sem conta ativa. */
    private final String resumoFicticio;

    public SessaoService(ISessaoRepository repository, IControleLoginRepository controleLogin,
                         ISessaoValidation validation, IContaRepository contas, ControleTentativas tentativas,
                         SessaoPropriedades propriedades, PasswordEncoder codificador, GeradorToken gerador,
                         Clock relogio) {
        this.repository = repository;
        this.controleLogin = controleLogin;
        this.validation = validation;
        this.contas = contas;
        this.tentativas = tentativas;
        this.propriedades = propriedades;
        this.codificador = codificador;
        this.gerador = gerador;
        this.relogio = relogio;
        this.resumoFicticio = codificador.encode(gerador.novoCodigo());
    }

    @Override
    @Transactional
    public ResultadoEntrada entrar(EntradaRequest entrada, String codigoAtual) {
        validation.validar(entrada);
        IControleLoginRepository.ControleLogin controle = controleLogin.travar();
        OffsetDateTime agora = OffsetDateTime.now(relogio);
        OptionalLong bloqueio = tentativas.bloqueioRestante(controle, agora);
        if (bloqueio.isPresent()) {
            return new ResultadoEntrada.Bloqueada(bloqueio.getAsLong());
        }
        Optional<ContaModel> conta = contaQueConfere(entrada.usuario(), entrada.senha());
        if (conta.isEmpty()) {
            OptionalLong inicioDoBloqueio = tentativas.registrarFalha(controle, agora);
            return inicioDoBloqueio.isPresent()
                    ? new ResultadoEntrada.Bloqueada(inicioDoBloqueio.getAsLong())
                    : new ResultadoEntrada.Recusada();
        }
        tentativas.zerar(controle);
        if (codigoAtual != null && !codigoAtual.isEmpty()) {
            repository.encerrar(gerador.resumo(codigoAtual), agora);
        }
        String codigo = gerador.novoCodigo();
        SessaoModel sessao = new SessaoModel();
        sessao.setTokenResumo(gerador.resumo(codigo));
        sessao.setContaId(conta.get().getId());
        sessao.setUsuario(conta.get().getUsuario());
        sessao.setIniciadaEm(agora);
        sessao.setExpiraEm(agora.plusHours(propriedades.duracaoHoras()));
        repository.inserir(sessao);
        log.info(MensagensSessao.LOG_ENTRADA);
        return new ResultadoEntrada.Aberta(new SessaoDTO(sessao.getUsuario(), segundosAte(agora, sessao)), codigo);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SessaoAtiva> sessaoAtiva(String codigo) {
        if (codigo == null || codigo.isEmpty()) {
            return Optional.empty();
        }
        OffsetDateTime agora = OffsetDateTime.now(relogio);
        return repository.buscarValidaPorResumo(gerador.resumo(codigo), agora)
                .map(s -> new SessaoAtiva(s.getId(), s.getContaId(), s.getUsuario(), segundosAte(agora, s)));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SessaoDTO> confirmar(String codigo) {
        return sessaoAtiva(codigo).map(s -> new SessaoDTO(s.usuario(), s.segundosRestantes()));
    }

    @Override
    @Transactional
    public void sair(String codigo) {
        if (codigo == null || codigo.isEmpty()) {
            return;
        }
        if (repository.encerrar(gerador.resumo(codigo), OffsetDateTime.now(relogio)) > 0) {
            log.info(MensagensSessao.LOG_SAIDA);
        }
    }

    /**
     * A conta ativa cujo usuário e senha conferem. O BCrypt roda uma única vez por tentativa:
     * com o resumo da conta ativa do usuário digitado, ou com o resumo fictício quando a conta
     * não existe, está desativada ou os campos passam dos limites, para o tempo não revelar o
     * que falhou.
     */
    private Optional<ContaModel> contaQueConfere(String usuarioDigitado, String senha) {
        String usuario = usuarioDigitado.strip().toLowerCase(Locale.ROOT);
        boolean dentroDosLimites = usuario.length() <= USUARIO_MAXIMO
                && senha.getBytes(StandardCharsets.UTF_8).length <= SENHA_MAXIMA_BYTES;
        if (!dentroDosLimites) {
            codificador.matches(COMPARACAO_FIXA, resumoFicticio);
            return Optional.empty();
        }
        Optional<ContaModel> conta = contas.buscarPorUsuario(usuario).filter(ContaModel::isAtivo);
        boolean senhaConfere = codificador.matches(senha,
                conta.map(ContaModel::getSenhaResumo).orElse(resumoFicticio));
        return senhaConfere ? conta : Optional.empty();
    }

    private static long segundosAte(OffsetDateTime agora, SessaoModel sessao) {
        return Math.max(Duration.between(agora, sessao.getExpiraEm()).getSeconds(), 0);
    }
}
