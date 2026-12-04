package br.com.beneditofogao.business.conta;

import br.com.beneditofogao.business.conta.IContaRepository.ContaListada;
import br.com.beneditofogao.business.sessao.ISessaoRepository;
import br.com.beneditofogao.business.sessao.SessaoAtiva;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
import br.com.beneditofogao.core.exceptions.RuleValidationException;
import java.text.Collator;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Listar, criar, redefinir a senha, desativar e reativar contas, na ordem do contrato de contas.
 * Toda ação abre a transação no método público, trava todas as linhas de {@code conta_admin} e
 * confere que o autor continua ativo (FR-022): duas desativações cruzadas ficam uma depois da
 * outra, e a segunda encontra o autor desativado. Como ninguém desativa a si mesmo, sempre sobra
 * uma conta ativa. Nenhuma conta é apagada.
 */
@Service
public class ContaService implements IContaService {

    private static final Logger log = LoggerFactory.getLogger(ContaService.class);
    private static final Locale PORTUGUES = Locale.of("pt", "BR");

    private final IContaRepository repository;
    private final IContaValidation validation;
    private final ISessaoRepository sessoes;
    private final PasswordEncoder codificador;
    private final Clock relogio;

    public ContaService(IContaRepository repository, IContaValidation validation, ISessaoRepository sessoes,
                        PasswordEncoder codificador, Clock relogio) {
        this.repository = repository;
        this.validation = validation;
        this.sessoes = sessoes;
        this.codificador = codificador;
        this.relogio = relogio;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ContaDTO> listar(SessaoAtiva sessao) {
        Collator collator = Collator.getInstance(PORTUGUES);
        return repository.listarComUltimoAcesso().stream()
                .sorted(Comparator.comparing(ContaListada::usuario, collator).thenComparing(ContaListada::id))
                .map(c -> dto(c, sessao))
                .toList();
    }

    @Override
    @Transactional
    public ContaDTO criar(SessaoAtiva sessao, NovaContaRequest pedido) {
        String usuario = validation.validarNovaConta(pedido);
        int contas = travarComAutorAtivo(sessao);
        if (repository.buscarPorUsuario(usuario).isPresent()) {
            throw new FieldValidationException(MensagensConta.CAMPO_USUARIO, MensagensConta.USUARIO_EM_USO);
        }
        if (contas >= MensagensConta.LIMITE_CONTAS) {
            throw new RuleValidationException(MensagensConta.LIMITE_DE_CONTAS);
        }
        ContaModel conta = new ContaModel();
        conta.setUsuario(usuario);
        conta.setSenhaResumo(codificador.encode(pedido.senha()));
        conta.setAtivo(true);
        Long id;
        try {
            id = repository.inserir(conta);
        } catch (DuplicateKeyException e) {
            throw new FieldValidationException(MensagensConta.CAMPO_USUARIO, MensagensConta.USUARIO_EM_USO);
        }
        log.info(MensagensConta.LOG_CONTA_CRIADA, id, sessao.contaId());
        return new ContaDTO(id, usuario, true, null, false);
    }

    @Override
    @Transactional
    public void redefinirSenha(SessaoAtiva sessao, Long id, RedefinicaoSenhaRequest pedido) {
        validation.validarRedefinicao(pedido);
        travarComAutorAtivo(sessao);
        ContaModel conta = repository.buscarPorId(id).orElseThrow(ContaNaoEncontradaException::new);
        if (conta.getId().equals(sessao.contaId())) {
            throw new RuleValidationException(MensagensConta.REDEFINIR_PROPRIA);
        }
        repository.atualizarSenha(id, codificador.encode(pedido.senha()));
        sessoes.encerrarDaConta(id, OffsetDateTime.now(relogio));
        log.info(MensagensConta.LOG_SENHA_REDEFINIDA, id, sessao.contaId());
    }

    @Override
    @Transactional
    public ContaDTO desativar(SessaoAtiva sessao, Long id) {
        travarComAutorAtivo(sessao);
        ContaModel conta = repository.buscarPorId(id).orElseThrow(ContaNaoEncontradaException::new);
        if (conta.getId().equals(sessao.contaId())) {
            throw new RuleValidationException(MensagensConta.DESATIVAR_PROPRIA);
        }
        if (conta.isAtivo()) {
            repository.atualizarSituacao(id, false);
            sessoes.encerrarDaConta(id, OffsetDateTime.now(relogio));
            log.info(MensagensConta.LOG_CONTA_DESATIVADA, id, sessao.contaId());
        }
        return contaDaLista(id, sessao);
    }

    @Override
    @Transactional
    public ContaDTO reativar(SessaoAtiva sessao, Long id) {
        travarComAutorAtivo(sessao);
        ContaModel conta = repository.buscarPorId(id).orElseThrow(ContaNaoEncontradaException::new);
        if (!conta.isAtivo()) {
            repository.atualizarSituacao(id, true);
            log.info(MensagensConta.LOG_CONTA_REATIVADA, id, sessao.contaId());
        }
        return contaDaLista(id, sessao);
    }

    /** Trava todas as contas, confere o autor ativo e devolve quantas contas existem. */
    private int travarComAutorAtivo(SessaoAtiva sessao) {
        List<IContaRepository.SituacaoConta> todas = repository.travarTodas();
        boolean ativo = todas.stream().anyMatch(s -> s.id().equals(sessao.contaId()) && s.ativa());
        if (!ativo) {
            throw new AutorDesativadoException();
        }
        return todas.size();
    }

    private ContaDTO contaDaLista(Long id, SessaoAtiva sessao) {
        return repository.listarComUltimoAcesso().stream()
                .filter(c -> c.id().equals(id))
                .findFirst()
                .map(c -> dto(c, sessao))
                .orElseThrow(ContaNaoEncontradaException::new);
    }

    private static ContaDTO dto(ContaListada conta, SessaoAtiva sessao) {
        return new ContaDTO(conta.id(), conta.usuario(), conta.ativa(), conta.ultimoAcesso(),
                conta.id().equals(sessao.contaId()));
    }
}
