package br.com.beneditofogao.business.dia;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Leitura do histórico de dias encerrados (HU-009). A validação, a lista e o
 * indicador de histórico vazio rodam na mesma transação somente de leitura com
 * isolamento REPEATABLE_READ, para virem do mesmo instante. Os totais do período
 * são a soma, com decimais exatos, dos mesmos itens devolvidos.
 */
@Service
public class HistoricoService implements IHistoricoService {

    private final IDiaRepository repository;
    private final IHistoricoValidation validation;
    private final HistoricoMapper mapper;
    private final Clock relogio;

    public HistoricoService(IDiaRepository repository, IHistoricoValidation validation,
                            HistoricoMapper mapper, Clock relogio) {
        this.repository = repository;
        this.validation = validation;
        this.mapper = mapper;
        this.relogio = relogio;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public HistoricoDTO listar(String dataInicial, String dataFinal) {
        PeriodoFiltro filtro = validation.interpretar(dataInicial, dataFinal);
        List<IDiaRepository.DiaComResumo> dias = repository.listarEncerradosComResumo(filtro);
        boolean historicoVazio = !repository.existeDiaEncerrado();

        BigDecimal entradas = BigDecimal.ZERO;
        BigDecimal despesas = BigDecimal.ZERO;
        BigDecimal sangrias = BigDecimal.ZERO;
        BigDecimal resultado = BigDecimal.ZERO;
        for (IDiaRepository.DiaComResumo dia : dias) {
            entradas = entradas.add(dia.resumo().totalEntradas());
            despesas = despesas.add(dia.resumo().totalDespesas());
            sangrias = sangrias.add(dia.resumo().totalSangrias());
            resultado = resultado.add(dia.resumo().resultado());
        }
        HistoricoMapper.Totais totais = new HistoricoMapper.Totais(dias.size(), entradas, despesas,
                sangrias, resultado);

        List<HistoricoMapper.Item> itens = dias.stream()
                .map(dia -> new HistoricoMapper.Item(dia.dia(), dia.resumo(), situacao(dia.dia().getDiferenca())))
                .toList();

        LocalDate hoje = LocalDate.now(relogio);
        return mapper.toDto(hoje, historicoVazio, totais, itens);
    }

    /** SOBRA, FALTA ou EXATO pelo sinal da diferença; nula quando o dia não tem conferência. */
    private static FechamentoCalculo.Situacao situacao(BigDecimal diferenca) {
        return diferenca == null ? null : FechamentoCalculo.situacao(diferenca);
    }
}
