package br.com.beneditofogao.business.dia;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Leitura do resumo do dia. O dia e as somas são lidos na mesma transação
 * somente de leitura com isolamento REPEATABLE_READ, para que todos os valores
 * venham do mesmo instante. Nada é gravado e nenhum dia é criado.
 */
@Service
public class ResumoDiaService implements IResumoDiaService {

    /** Só dígitos ASCII: sem sinal, sem espaço e sem dígitos de outros alfabetos. */
    private static final Pattern SOMENTE_DIGITOS = Pattern.compile("[0-9]+");

    private final IDiaRepository diaRepository;
    private final IResumoDiaRepository repository;
    private final IDiaValidation validation;
    private final ResumoDiaMapper mapper;

    public ResumoDiaService(IDiaRepository diaRepository, IResumoDiaRepository repository,
                            IDiaValidation validation, ResumoDiaMapper mapper) {
        this.diaRepository = diaRepository;
        this.repository = repository;
        this.validation = validation;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ResumoDiaDTO obterResumo(String diaId) {
        if (diaId == null || !SOMENTE_DIGITOS.matcher(diaId).matches()) {
            throw new DiaNaoEncontradoException();
        }
        Long id = validation.interpretarDiaId(diaId);
        DiaModel dia = diaRepository.buscarPorId(id).orElseThrow(DiaNaoEncontradoException::new);

        ResumoDiaTotais totais = repository.somarTotais(id);
        BigDecimal dinheiroEmGaveta = totais.vendasEmDinheiro().subtract(totais.saidasDaGaveta());
        BigDecimal recebimentosDigitais = ResumoDiaMapper.formasDigitais().stream()
                .map(totais::totalDaForma)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal resultado = totais.totalEntradas().subtract(totais.despesas());

        return mapper.toDto(dia, new ResumoDiaMapper.Valores(
                totais, dinheiroEmGaveta, recebimentosDigitais, resultado));
    }
}
