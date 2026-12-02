package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.services.GenericService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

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
    protected DiaDTO toDTO(DiaModel entity) {
        long total = repository.contarLancamentos(entity.getId());
        boolean dataAnterior = entity.getDataInicio() != null
                && entity.getDataInicio().isBefore(LocalDate.now(relogio));
        return mapper.toDto(entity, total, dataAnterior);
    }
}
