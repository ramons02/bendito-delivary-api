package br.com.beneditofogao.business.sessao;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Entrada, confirmação e saída do administrador. A senha é conferida pelo BCrypt
 * uma única vez por tentativa, mesmo com o usuário errado, para o tempo de
 * resposta não revelar qual dos dois falhou.
 *
 * <p>As tentativas erradas seguidas são contadas na linha única de
 * {@code controle_login}, global para a instalação. A linha é lida sob trava na mesma
 * transação da entrada, para que tentativas simultâneas contem uma vez cada uma.
 */
@Service
public class SessaoService implements ISessaoService {

    private static final Logger log = LoggerFactory.getLogger(SessaoService.class);

    /** Limite do BCrypt: acima dele o codificador recusa a senha com exceção. */
    static final int SENHA_MAXIMA_BYTES = 72;
    /** Texto de tamanho válido comparado no lugar da senha longa demais, para gastar o mesmo tempo. */
    static final String COMPARACAO_FIXA = "comparacao-de-tempo-igual";

    private final ISessaoRepository repository;
    private final IControleLoginRepository controleLogin;
    private final ISessaoValidation validation;
    private final CredencialAdministrador credencial;
    private final SessaoPropriedades propriedades;
    private final PasswordEncoder codificador;
    private final GeradorToken gerador;
    private final Clock relogio;

    public SessaoService(ISessaoRepository repository, IControleLoginRepository controleLogin,
                         ISessaoValidation validation, CredencialAdministrador credencial,
                         SessaoPropriedades propriedades, PasswordEncoder codificador, GeradorToken gerador,
                         Clock relogio) {
        this.repository = repository;
        this.controleLogin = controleLogin;
        this.validation = validation;
        this.credencial = credencial;
        this.propriedades = propriedades;
        this.codificador = codificador;
        this.gerador = gerador;
        this.relogio = relogio;
    }

    @Override
    @Transactional
    public ResultadoEntrada entrar(EntradaRequest entrada, String codigoAtual) {
        validation.validar(entrada);
        IControleLoginRepository.ControleLogin controle = controleLogin.travar();
        OffsetDateTime agora = OffsetDateTime.now(relogio);
        OffsetDateTime bloqueadoAte = controle.bloqueadoAte();
        if (bloqueadoAte != null && bloqueadoAte.isAfter(agora)) {
            return new ResultadoEntrada.Bloqueada(segundosAte(agora, bloqueadoAte));
        }
        Optional<CredencialAdministrador.Conta> conta = contaQueConfere(entrada.usuario(), entrada.senha());
        if (conta.isEmpty()) {
            log.warn(MensagensSessao.LOG_TENTATIVA_RECUSADA);
            int falhas = controle.falhasSeguidas() + 1;
            if (falhas < propriedades.maxTentativas()) {
                controleLogin.atualizar(falhas, bloqueadoAte);
                return new ResultadoEntrada.Recusada();
            }
            int segundos = propriedades.bloqueioSegundos();
            controleLogin.atualizar(0, agora.plusSeconds(segundos));
            log.warn(MensagensSessao.LOG_BLOQUEIO, segundos);
            return new ResultadoEntrada.Bloqueada(segundos);
        }
        controleLogin.atualizar(0, bloqueadoAte);
        if (codigoAtual != null && !codigoAtual.isEmpty()) {
            repository.encerrar(gerador.resumo(codigoAtual), agora);
        }
        String codigo = gerador.novoCodigo();
        SessaoModel sessao = new SessaoModel();
        sessao.setTokenResumo(gerador.resumo(codigo));
        sessao.setUsuario(conta.get().usuario());
        sessao.setIniciadaEm(agora);
        sessao.setExpiraEm(agora.plusHours(propriedades.duracaoHoras()));
        repository.inserir(sessao);
        log.info(MensagensSessao.LOG_ENTRADA);
        return new ResultadoEntrada.Aberta(dto(sessao, agora), codigo);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SessaoDTO> confirmar(String codigo) {
        if (codigo == null || codigo.isEmpty()) {
            return Optional.empty();
        }
        OffsetDateTime agora = OffsetDateTime.now(relogio);
        return repository.buscarValidaPorResumo(gerador.resumo(codigo), agora).map(s -> dto(s, agora));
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
     * A conta cujo usuário e senha conferem. O BCrypt roda uma única vez por tentativa: com o
     * resumo da conta do usuário digitado, ou com o da conta principal quando o usuário não
     * existe ou passa dos limites, para o tempo não revelar o que falhou.
     */
    private Optional<CredencialAdministrador.Conta> contaQueConfere(String usuarioDigitado, String senha) {
        String usuario = usuarioDigitado.strip().toLowerCase(Locale.ROOT);
        boolean dentroDosLimites = usuario.length() <= CredencialAdministrador.USUARIO_MAXIMO
                && senha.getBytes(StandardCharsets.UTF_8).length <= SENHA_MAXIMA_BYTES;
        if (!dentroDosLimites) {
            codificador.matches(COMPARACAO_FIXA, credencial.senhaResumo());
            return Optional.empty();
        }
        Optional<CredencialAdministrador.Conta> conta = credencial.buscar(usuario);
        boolean senhaConfere = codificador.matches(senha,
                conta.map(CredencialAdministrador.Conta::senhaResumo).orElse(credencial.senhaResumo()));
        return senhaConfere ? conta : Optional.empty();
    }

    /** Segundos inteiros até o fim do bloqueio, arredondados para cima, no mínimo 1. */
    private static long segundosAte(OffsetDateTime agora, OffsetDateTime fim) {
        Duration falta = Duration.between(agora, fim);
        long segundos = falta.getSeconds() + (falta.getNano() > 0 ? 1 : 0);
        return Math.max(segundos, 1);
    }

    private SessaoDTO dto(SessaoModel sessao, OffsetDateTime agora) {
        long segundos = Duration.between(agora, sessao.getExpiraEm()).getSeconds();
        String usuario = sessao.getUsuario() != null ? sessao.getUsuario() : credencial.usuario();
        return new SessaoDTO(usuario, Math.max(segundos, 0));
    }
}
