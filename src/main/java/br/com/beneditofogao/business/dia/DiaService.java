package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.exceptions.BusinessException;
import br.com.beneditofogao.core.services.GenericService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service("businessDiaService")
public class DiaService extends GenericService<DiaModel, DiaDTO, IDiaRepository> implements IDiaService {

    private final DiaMapper mapper;
    private final IDiaValidation validation;
    private final Clock relogio;

    public DiaService(IDiaRepository repository, DiaMapper mapper, IDiaValidation validation, Clock relogio) {
        super(repository, "Dia");
        this.mapper = mapper;
        this.validation = validation;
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

    @Override
    @Transactional
    public EncerramentoDiaDTO encerrarDia(String diaId) {
        Long id = validation.interpretarDiaId(diaId);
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

        OffsetDateTime agora = OffsetDateTime.now(relogio).withNano(0);
        dia.setEstado(EstadoDia.ENCERRADO);
        dia.setEncerradoEm(agora);
        repository.encerrar(dia);

        DiaModel novo = new DiaModel();
        novo.setDataInicio(agora.toLocalDate());
        novo.setHoraInicio(agora.toLocalTime());
        novo.setEstado(EstadoDia.EM_ANDAMENTO);
        novo.setAtivo(true);
        validation.validar(novo);
        novo = repository.inserirNovoDia(novo);

        return new EncerramentoDiaDTO(toDTO(dia), toDTO(novo));
    }

    @Override
    public List<DiaDTO> listarEncerrados() {
        return repository.listarEncerradosComResumo().stream()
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
