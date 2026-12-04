package br.com.beneditofogao.business.sessao;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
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
 */
@Service
public class SessaoService implements ISessaoService {

    private static final Logger log = LoggerFactory.getLogger(SessaoService.class);

    /** Limite do BCrypt: acima dele o codificador recusa a senha com exceção. */
    static final int SENHA_MAXIMA_BYTES = 72;
    /** Texto de tamanho válido comparado no lugar da senha longa demais, para gastar o mesmo tempo. */
    static final String COMPARACAO_FIXA = "comparacao-de-tempo-igual";

    private final ISessaoRepository repository;
    private final ISessaoValidation validation;
    private final CredencialAdministrador credencial;
    private final SessaoPropriedades propriedades;
    private final PasswordEncoder codificador;
    private final GeradorToken gerador;
    private final Clock relogio;

    public SessaoService(ISessaoRepository repository, ISessaoValidation validation,
                         CredencialAdministrador credencial, SessaoPropriedades propriedades,
                         PasswordEncoder codificador, GeradorToken gerador, Clock relogio) {
        this.repository = repository;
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
        if (!credencialConfere(entrada.usuario(), entrada.senha())) {
            log.warn(MensagensSessao.LOG_TENTATIVA_RECUSADA);
            return new ResultadoEntrada.Recusada();
        }
        OffsetDateTime agora = OffsetDateTime.now(relogio);
        if (codigoAtual != null && !codigoAtual.isEmpty()) {
            repository.encerrar(gerador.resumo(codigoAtual), agora);
        }
        String codigo = gerador.novoCodigo();
        SessaoModel sessao = new SessaoModel();
        sessao.setTokenResumo(gerador.resumo(codigo));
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

    private boolean credencialConfere(String usuarioDigitado, String senha) {
        String usuario = usuarioDigitado.strip().toLowerCase(Locale.ROOT);
        boolean dentroDosLimites = usuario.length() <= CredencialAdministrador.USUARIO_MAXIMO
                && senha.getBytes(StandardCharsets.UTF_8).length <= SENHA_MAXIMA_BYTES;
        if (!dentroDosLimites) {
            codificador.matches(COMPARACAO_FIXA, credencial.senhaResumo());
            return false;
        }
        boolean senhaConfere = codificador.matches(senha, credencial.senhaResumo());
        boolean usuarioConfere = MessageDigest.isEqual(usuario.getBytes(StandardCharsets.UTF_8),
                credencial.usuario().getBytes(StandardCharsets.UTF_8));
        return senhaConfere && usuarioConfere;
    }

    private SessaoDTO dto(SessaoModel sessao, OffsetDateTime agora) {
        long segundos = Duration.between(agora, sessao.getExpiraEm()).getSeconds();
        return new SessaoDTO(credencial.usuario(), Math.max(segundos, 0));
    }
}
