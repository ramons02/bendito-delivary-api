package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.exceptions.BusinessException;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
import br.com.beneditofogao.core.services.GenericService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service("businessDiaService")
public class DiaService extends GenericService<DiaModel, DiaDTO, IDiaRepository> implements IDiaService {

    private final DiaMapper mapper;
    private final IDiaValidation validation;
    private final IFechamentoValidation fechamentoValidation;
    private final IResumoDiaRepository resumoRepository;
    private final Clock relogio;

    public DiaService(IDiaRepository repository, DiaMapper mapper, IDiaValidation validation,
                      IFechamentoValidation fechamentoValidation, IResumoDiaRepository resumoRepository,
                      Clock relogio) {
        super(repository, "Dia");
        this.mapper = mapper;
        this.validation = validation;
        this.fechamentoValidation = fechamentoValidation;
        this.resumoRepository = resumoRepository;
        this.relogio = relogio;
    }

    @Override
    public DiaDTO buscarAtual() {
        DiaModel dia = repository.buscarEmAndamento().orElseGet(this::criarEmAndamento);
        return toDTO(dia);
    }

    private DiaModel criarEmAndamento() {
        DiaModel dia = new DiaModel();
        dia.setDataInicio(LocalDate.now(relogio));
        dia.setHoraInicio(LocalTime.now(relogio).withNano(0));
        dia.setEstado(EstadoDia.EM_ANDAMENTO);
        dia.setAtivo(true);
        validation.validar(dia);
        try {
            return repository.salvar(dia);
        } catch (DataIntegrityViolationException e) {
            // Outra chamada criou o dia entre a leitura e a inserção. A restrição de
            // unicidade garante que exista apenas um, então devolvemos o já gravado.
            return repository.buscarEmAndamento().orElseThrow(() -> e);
        }
    }

    /**
     * Ordem do contrato: diaId presente, valores, existência do dia, dia em andamento
     * e dia com movimentações. Lê o dia sem trava, numa transação só de leitura.
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ConferenciaDTO conferirCaixa(FechamentoEntradaDTO entrada) {
        FechamentoEntradaDTO corpo = entrada == null ? FechamentoEntradaDTO.vazia() : entrada;
        exigirDiaId(corpo.diaId());
        ValoresFechamento valores = fechamentoValidation.validar(corpo, false);
        Long id = validation.interpretarDiaId(corpo.diaId());
        DiaModel dia = repository.buscarPorId(id).orElseThrow(DiaNaoEncontradoException::new);
        if (dia.getEstado() != EstadoDia.EM_ANDAMENTO) {
            throw new BusinessException(DiaMensagens.DIA_JA_ENCERRADO);
        }
        validation.validarTemMovimentacoes(repository.existeLancamento(id));

        BigDecimal esperado = FechamentoCalculo.esperado(dinheiroEmGaveta(id), valores.trocoInicial());
        BigDecimal diferenca = FechamentoCalculo.diferenca(valores.valorContado(), esperado);
        return new ConferenciaDTO(id, texto(valores.trocoInicial()), texto(esperado),
                texto(valores.valorContado()), texto(diferenca),
                FechamentoCalculo.situacao(diferenca).name());
    }

    /**
     * Transição da HU-002 com os valores da conferência. Depois da trava e das regras
     * de dia, recalcula o esperado na mesma transação e recusa se mudou, para que o
     * dia nunca seja encerrado com uma diferença que o responsável não viu.
     */
    @Override
    @Transactional
    public EncerramentoDiaDTO encerrarDia(FechamentoEntradaDTO entrada) {
        FechamentoEntradaDTO corpo = entrada == null ? FechamentoEntradaDTO.vazia() : entrada;
        exigirDiaId(corpo.diaId());
        ValoresFechamento valores = fechamentoValidation.validar(corpo, true);
        Long id = validation.interpretarDiaId(corpo.diaId());
        DiaModel dia = repository.buscarPorId(id)
                .orElseThrow(() -> new DiaNaoEncontradoException());

        DiaModel emAndamento = repository.buscarEmAndamentoParaAtualizacao().orElse(null);
        if (emAndamento == null) {
            // A leitura com bloqueio pode não enxergar o dia novo criado por outra
            // requisição que commitou depois do início da leitura. Uma leitura nova
            // enxerga o dia atual: se ele existe, o dia informado já foi encerrado.
            if (repository.buscarEmAndamento().isPresent()) {
                throw new BusinessException(DiaMensagens.DIA_JA_ENCERRADO);
            }
            throw new SemDiaEmAndamentoException();
        }
        validation.validarEncerramento(dia, emAndamento);
        validation.validarTemMovimentacoes(repository.existeLancamento(id));

        BigDecimal esperado = FechamentoCalculo.esperado(dinheiroEmGaveta(id), valores.trocoInicial());
        if (esperado.compareTo(valores.valorEsperado()) != 0) {
            throw new BusinessException(FechamentoMensagens.CONFERENCIA_DESATUALIZADA);
        }

        OffsetDateTime agora = OffsetDateTime.now(relogio).withNano(0);
        dia.setEstado(EstadoDia.ENCERRADO);
        dia.setEncerradoEm(agora);
        dia.setTrocoInicial(valores.trocoInicial());
        dia.setValorEsperado(esperado);
        dia.setValorContado(valores.valorContado());
        dia.setDiferenca(FechamentoCalculo.diferenca(valores.valorContado(), esperado));
        repository.encerrar(dia);

        DiaModel novo = new DiaModel();
        novo.setDataInicio(agora.toLocalDate());
        novo.setHoraInicio(agora.toLocalTime());
        novo.setEstado(EstadoDia.EM_ANDAMENTO);
        novo.setAtivo(true);
        validation.validar(novo);
        novo = repository.inserirNovoDia(novo);

        return new EncerramentoDiaDTO(mapper.comConferencia(toDTO(dia), dia), toDTO(novo));
    }

    /** Só a presença do diaId vem antes dos valores; o formato dele é conferido depois. */
    private void exigirDiaId(String diaId) {
        if (diaId == null || diaId.isBlank()) {
            throw new FieldValidationException("diaId", DiaMensagens.DIA_ID_OBRIGATORIO);
        }
    }

    /** Dinheiro em gaveta do resumo da HU-006: vendas em dinheiro menos saídas da gaveta. */
    private BigDecimal dinheiroEmGaveta(Long diaId) {
        ResumoDiaTotais totais = resumoRepository.somarTotais(diaId);
        return totais.vendasEmDinheiro().subtract(totais.saidasDaGaveta());
    }

    private static String texto(BigDecimal valor) {
        return valor.setScale(2, java.math.RoundingMode.UNNECESSARY).toPlainString();
    }

    @Override
    public List<DiaDTO> listarEncerrados() {
        return repository.listarEncerradosComResumo(PeriodoFiltro.semFiltro()).stream()
                .map(item -> mapper.toDto(item.dia(), item.resumo(), false))
                .toList();
    }

    @Override
    protected DiaDTO toDTO(DiaModel entity) {
        DiaResumo resumo = repository.resumo(entity.getId());
        boolean dataAnterior = entity.getDataInicio() != null
                && entity.getDataInicio().isBefore(LocalDate.now(relogio));
        return mapper.toDto(entity, resumo, dataAnterior);
    }
}
