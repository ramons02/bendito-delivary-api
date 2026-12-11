package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.business.dia.DiaLancamentoGuard;
import br.com.beneditofogao.business.dia.DiaModel;
import br.com.beneditofogao.business.dia.DiaNaoEncontradoException;
import br.com.beneditofogao.business.dia.IDiaRepository;
import br.com.beneditofogao.business.dia.IdRotaFormato;
import br.com.beneditofogao.core.exceptions.BusinessException;
import br.com.beneditofogao.core.services.GenericService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service("businessLancamentoService")
public class LancamentoService
        extends GenericService<LancamentoModel, LancamentoDTO, ILancamentoRepository>
        implements ILancamentoService {

    private final LancamentoMapper mapper;
    private final ILancamentoValidation validation;
    private final DiaLancamentoGuard guard;
    private final Clock relogio;
    private final IDiaRepository diaRepository;

    public LancamentoService(ILancamentoRepository repository, LancamentoMapper mapper,
                             ILancamentoValidation validation, DiaLancamentoGuard guard,
                             Clock relogio, IDiaRepository diaRepository) {
        super(repository, "Lançamento");
        this.mapper = mapper;
        this.validation = validation;
        this.guard = guard;
        this.relogio = relogio;
        this.diaRepository = diaRepository;
    }

    /**
     * Listagem das movimentações de um dia, em andamento ou encerrado. O dia é lido
     * sem trava e na mesma transação somente de leitura das movimentações, com
     * isolamento REPEATABLE_READ, para que o estado e os itens sejam do mesmo instante.
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public MovimentacoesDiaDTO listar(String diaId) {
        Long id = IdRotaFormato.interpretar(diaId).orElseThrow(DiaNaoEncontradoException::new);
        DiaModel dia = diaRepository.buscarPorId(id).orElseThrow(DiaNaoEncontradoException::new);
        List<LancamentoDTO> itens = repository.listarPorDia(dia.getId()).stream()
                .map(mapper::toDto)
                .toList();
        return new MovimentacoesDiaDTO(dia.getId(), dia.getEstado().name(), itens);
    }

    /**
     * A transação é aberta aqui: a chamada a registrarVenda e a registrarSaida na
     * mesma instância não passa pelo proxy do Spring, e sem isso a gravação ficaria
     * sem a trava do dia.
     */
    @Override
    @Transactional
    public LancamentoDTO registrar(String diaId, LancamentoDTO entrada) {
        LancamentoDTO dados = entrada == null ? new LancamentoDTO() : entrada;
        validation.validar(dados);
        if (LancamentoTipo.SAIDA.name().equals(dados.getTipo())) {
            return registrarSaida(diaId, dados);
        }
        return registrarVenda(diaId, dados);
    }

    @Override
    @Transactional
    public LancamentoDTO registrarVenda(String diaId, LancamentoDTO entrada) {
        return registrarVenda(diaId, entrada, OrigemLancamento.MANUAL);
    }

    @Override
    @Transactional
    public LancamentoDTO registrarVenda(String diaId, LancamentoDTO entrada, OrigemLancamento origem) {
        LancamentoDTO dados = entrada == null ? new LancamentoDTO() : entrada;
        validation.validarVenda(dados);

        // A guarda trava a linha do dia e confere, na mesma transação, que ele é o
        // dia em andamento. Sem isso existiria uma janela entre a validação e a gravação.
        DiaModel dia = guard.validar(diaId);

        LancamentoModel lancamento = new LancamentoModel();
        lancamento.setDiaId(dia.getId());
        lancamento.setTipo(LancamentoTipo.VENDA);
        lancamento.setValor(validation.interpretarValor(dados.getValor()));
        lancamento.setCanal(validation.interpretarCanal(dados.getCanal()));
        lancamento.setFormaPagamento(validation.interpretarFormaPagamento(dados.getFormaPagamento()));
        if (lancamento.getFormaPagamento() == FormaPagamento.DINHEIRO) {
            // Troco em decimal exato, calculado só aqui. O troco enviado pela tela é ignorado.
            BigDecimal recebido = validation.interpretarValorRecebido(dados.getValorRecebido());
            lancamento.setValorRecebido(recebido);
            lancamento.setTroco(recebido.subtract(lancamento.getValor()));
        }
        lancamento.setDescricao(validation.normalizarDescricao(dados.getDescricao()));
        lancamento.setOrigem(origem);
        lancamento.setRegistradoEm(OffsetDateTime.now(relogio).withNano(0));

        return mapper.toDto(repository.inserir(lancamento));
    }

    /**
     * Não valida os campos, que já foram conferidos por registrar, mas não depende de
     * a entrada vir normalizada: apara o valor e a descrição e trata como ausentes a
     * descrição, a categoria e a origem do recurso vazias. Não consulta o dinheiro em
     * gaveta: a saída da gaveta é gravada mesmo que o saldo fique negativo.
     */
    @Override
    @Transactional
    public LancamentoDTO registrarSaida(String diaId, LancamentoDTO entrada) {
        DiaModel dia = guard.validar(diaId);

        CategoriaSaida categoria = validation.interpretarCategoria(entrada.getCategoria().trim());
        String origemRecurso = entrada.getOrigemRecurso() == null ? null : entrada.getOrigemRecurso().trim();

        LancamentoModel lancamento = new LancamentoModel();
        lancamento.setDiaId(dia.getId());
        lancamento.setTipo(LancamentoTipo.SAIDA);
        lancamento.setValor(validation.interpretarValor(entrada.getValor()));
        lancamento.setCategoria(categoria);
        lancamento.setOrigemRecurso(validation.interpretarOrigemRecurso(origemRecurso, categoria));
        lancamento.setDescricao(validation.normalizarDescricao(entrada.getDescricao()));
        lancamento.setOrigem(OrigemLancamento.MANUAL);
        lancamento.setRegistradoEm(OffsetDateTime.now(relogio).withNano(0));

        return mapper.toDto(repository.inserir(lancamento));
    }

    /**
     * As verificações seguem a ordem do contrato, todas na mesma transação: o dia
     * existe, a guarda trava o dia e confere que ele está em andamento, a
     * movimentação existe naquele dia e ainda não foi estornada. A trava do dia
     * serializa o estorno com outro estorno e com o fechamento do dia.
     */
    @Override
    @Transactional
    public LancamentoDTO estornar(String diaId, String lancamentoId) {
        Long idDia = IdRotaFormato.interpretar(diaId).orElseThrow(DiaNaoEncontradoException::new);
        diaRepository.buscarPorId(idDia).orElseThrow(DiaNaoEncontradoException::new);
        DiaModel dia = guard.validar(idDia.toString());

        LancamentoModel lancamento = IdRotaFormato.interpretar(lancamentoId)
                .flatMap(id -> repository.buscarPorIdNoDia(id, dia.getId()))
                .orElseThrow(LancamentoNaoEncontradoException::new);
        if (lancamento.getEstornadoEm() != null) {
            throw new BusinessException(MensagensLancamento.MOVIMENTACAO_JA_ESTORNADA);
        }

        OffsetDateTime instante = OffsetDateTime.now(relogio).withNano(0);
        if (repository.marcarEstornado(lancamento.getId(), dia.getId(), instante) == 0) {
            throw new BusinessException(MensagensLancamento.MOVIMENTACAO_JA_ESTORNADA);
        }
        lancamento.setEstornadoEm(instante);
        return mapper.toDto(lancamento);
    }

    @Override
    protected LancamentoDTO toDTO(LancamentoModel entity) {
        return mapper.toDto(entity);
    }
}
