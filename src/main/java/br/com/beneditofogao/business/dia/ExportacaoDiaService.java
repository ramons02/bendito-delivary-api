package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.business.lancamento.ILancamentoRepository;
import br.com.beneditofogao.business.lancamento.LancamentoModel;
import br.com.beneditofogao.business.pedido.IItensVendidosService;
import br.com.beneditofogao.core.exceptions.BusinessException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Exportação dos relatórios em CSV (HU-011). Cada método de entrada abre uma
 * transação somente de leitura com isolamento REPEATABLE_READ, para que as linhas
 * e os totais de um arquivo venham do mesmo instante. Nada é gravado.
 *
 * <p>Não há mensagem própria: o período usa as recusas do {@link IHistoricoValidation}
 * da HU-009, e o dia em andamento, a {@link DiaMensagens#DIA_NAO_ENCERRADO} da HU-010.
 */
@Service
public class ExportacaoDiaService implements IExportacaoDiaService {

    static final String NOME_LISTA = "caixas-bendito-fogao.csv";
    private static final DateTimeFormatter DATA_DO_NOME = DateTimeFormatter.ofPattern("dd-MM-uuuu");

    private final IDiaRepository diaRepository;
    private final IHistoricoValidation periodoValidation;
    private final IResumoDiaRepository resumoRepository;
    private final IDetalheDiaRepository detalheRepository;
    private final ILancamentoRepository lancamentoRepository;
    private final IItensVendidosService itensVendidosService;
    private final ExportacaoCsvMapper mapper;

    public ExportacaoDiaService(IDiaRepository diaRepository, IHistoricoValidation periodoValidation,
                                IResumoDiaRepository resumoRepository, IDetalheDiaRepository detalheRepository,
                                ILancamentoRepository lancamentoRepository, IItensVendidosService itensVendidosService,
                                ExportacaoCsvMapper mapper) {
        this.diaRepository = diaRepository;
        this.periodoValidation = periodoValidation;
        this.resumoRepository = resumoRepository;
        this.detalheRepository = detalheRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.itensVendidosService = itensVendidosService;
        this.mapper = mapper;
    }

    /**
     * Lê os dias pela mesma consulta do histórico da HU-009, que já traz os campos
     * do fechamento e as somas sem os estornados, na mesma ordem da lista da tela.
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ArquivoCsv exportarLista(String dataInicial, String dataFinal) {
        PeriodoFiltro filtro = periodoValidation.interpretar(dataInicial, dataFinal);
        List<LinhaExportacaoLista> linhas = diaRepository.listarEncerradosComResumo(filtro).stream()
                .map(LinhaExportacaoLista::de)
                .toList();

        BigDecimal entradas = BigDecimal.ZERO;
        BigDecimal despesas = BigDecimal.ZERO;
        BigDecimal sangrias = BigDecimal.ZERO;
        BigDecimal resultado = BigDecimal.ZERO;
        for (LinhaExportacaoLista linha : linhas) {
            entradas = entradas.add(linha.totalEntradas());
            despesas = despesas.add(linha.despesas());
            sangrias = sangrias.add(linha.sangrias());
            resultado = resultado.add(linha.resultado());
        }
        ExportacaoCsvMapper.TotalLista total = new ExportacaoCsvMapper.TotalLista(linhas.size(), entradas,
                despesas, sangrias, resultado);

        return arquivo(NOME_LISTA, mapper.montarLista(linhas, total));
    }

    /**
     * Reaproveita as leituras das outras histórias: o dia pela busca sem bloqueio da
     * HU-002, os totais pelo resumo da HU-006, o fechamento da HU-008 pela leitura do
     * detalhe da HU-010, as movimentações pela listagem da HU-007, na ordem dela, e a
     * relação de itens vendidos pela mesma leitura da aba de pedidos e do detalhe, que
     * entra na transação aberta aqui. Com a relação vazia, o bloco não sai no arquivo.
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ArquivoCsv exportarDetalhe(String diaId) {
        Long id = IdRotaFormato.interpretar(diaId).orElseThrow(DiaNaoEncontradoException::new);
        DiaModel dia = diaRepository.buscarPorId(id).orElseThrow(DiaNaoEncontradoException::new);
        if (dia.getEstado() != EstadoDia.ENCERRADO) {
            throw new BusinessException(DiaMensagens.DIA_NAO_ENCERRADO);
        }

        ResumoDiaTotais totais = resumoRepository.somarTotais(id);
        FechamentoValores fechamento = detalheRepository.buscarFechamento(id);
        List<LancamentoModel> movimentacoes = lancamentoRepository.listarPorDia(id);
        List<ItemVendidoDetalheDTO> itens =
                DetalheDiaMapper.itensVendidos(itensVendidosService.listarPorDia(id));

        String nome = "caixa-" + DATA_DO_NOME.format(dia.getDataInicio()) + ".csv";
        return arquivo(nome, mapper.montarDetalhe(dia, totais, fechamento, itens, movimentacoes));
    }

    private static ArquivoCsv arquivo(String nome, String csv) {
        return new ArquivoCsv(nome, csv.getBytes(StandardCharsets.UTF_8));
    }
}
