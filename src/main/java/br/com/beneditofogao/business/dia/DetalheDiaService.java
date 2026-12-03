package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.business.lancamento.ILancamentoService;
import br.com.beneditofogao.business.lancamento.LancamentoDTO;
import br.com.beneditofogao.core.exceptions.BusinessException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consulta detalhada de um dia encerrado (HU-010). A transação somente de leitura
 * com isolamento REPEATABLE_READ é aberta aqui, e o resumo e a listagem chamados
 * entram nela (propagação padrão), para que todas as partes venham do mesmo
 * instante. Nada é gravado.
 */
@Service
public class DetalheDiaService implements IDetalheDiaService {

    private final IDiaRepository diaRepository;
    private final IResumoDiaService resumoService;
    private final IDetalheDiaRepository repository;
    private final ILancamentoService lancamentoService;
    private final DetalheDiaMapper mapper;

    public DetalheDiaService(IDiaRepository diaRepository, IResumoDiaService resumoService,
                             IDetalheDiaRepository repository, ILancamentoService lancamentoService,
                             DetalheDiaMapper mapper) {
        this.diaRepository = diaRepository;
        this.resumoService = resumoService;
        this.repository = repository;
        this.lancamentoService = lancamentoService;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public DetalheDiaDTO obterDetalhe(String diaId) {
        Long id = IdRotaFormato.interpretar(diaId).orElseThrow(DiaNaoEncontradoException::new);
        DiaModel dia = diaRepository.buscarPorId(id).orElseThrow(DiaNaoEncontradoException::new);
        if (dia.getEstado() != EstadoDia.ENCERRADO) {
            throw new BusinessException(DiaMensagens.DIA_NAO_ENCERRADO);
        }

        // O texto normalizado (sem zeros à esquerda) é o mesmo que as rotas vizinhas recebem.
        String idTexto = id.toString();
        ResumoDiaDTO resumo = resumoService.obterResumo(idTexto);
        FechamentoValores fechamento = repository.buscarFechamento(id);
        List<LancamentoDTO> movimentacoes = lancamentoService.listar(idTexto).getItens();
        FechamentoCalculo.Situacao situacao = fechamento.conferido()
                ? FechamentoCalculo.situacao(fechamento.diferenca())
                : null;
        List<PedidoDetalheDTO> pedidos = repository.listarPedidos(id);

        return mapper.toDto(new DetalheDiaMapper.Partes(dia, resumo, fechamento, situacao,
                movimentacoes, pedidos));
    }
}
