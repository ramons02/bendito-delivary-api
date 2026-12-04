package br.com.beneditofogao.business.pedido;

import br.com.beneditofogao.business.cardapio.IItemCardapioRepository;
import br.com.beneditofogao.business.cardapio.ItemCardapioModel;
import br.com.beneditofogao.business.dia.DiaLancamentoGuard;
import br.com.beneditofogao.business.dia.DiaModel;
import br.com.beneditofogao.business.dia.DiaNaoEncontradoException;
import br.com.beneditofogao.business.dia.IDiaRepository;
import br.com.beneditofogao.business.dia.IdRotaFormato;
import br.com.beneditofogao.business.lancamento.ILancamentoRepository;
import br.com.beneditofogao.business.lancamento.ILancamentoService;
import br.com.beneditofogao.business.lancamento.LancamentoDTO;
import br.com.beneditofogao.business.lancamento.LancamentoModel;
import br.com.beneditofogao.business.lancamento.LancamentoTipo;
import br.com.beneditofogao.business.lancamento.OrigemLancamento;
import br.com.beneditofogao.business.pedido.IPedidoValidation.ItemConferido;
import br.com.beneditofogao.business.pedido.IPedidoValidation.PedidoConferido;
import br.com.beneditofogao.core.exceptions.BusinessException;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PedidoService implements IPedidoService {

    private final IPedidoValidation validation;
    private final IPedidoRepository repository;
    private final IItemCardapioRepository cardapioRepository;
    private final ILancamentoService lancamentoService;
    private final DiaLancamentoGuard guard;
    private final PedidoMapper mapper;
    private final IDiaRepository diaRepository;
    private final ILancamentoRepository lancamentoRepository;

    public PedidoService(IPedidoValidation validation, IPedidoRepository repository,
                         IItemCardapioRepository cardapioRepository, ILancamentoService lancamentoService,
                         DiaLancamentoGuard guard, PedidoMapper mapper, IDiaRepository diaRepository,
                         ILancamentoRepository lancamentoRepository) {
        this.validation = validation;
        this.repository = repository;
        this.cardapioRepository = cardapioRepository;
        this.lancamentoService = lancamentoService;
        this.guard = guard;
        this.mapper = mapper;
        this.diaRepository = diaRepository;
        this.lancamentoRepository = lancamentoRepository;
    }

    /**
     * A transação é aberta aqui e a venda participa dela. Ordem do contrato: campos do
     * corpo, dia (a guarda trava a linha e confere que é o dia em andamento), itens no
     * cardápio lidos com FOR SHARE, total recalculado, número, venda, pedido e itens.
     */
    @Override
    @Transactional
    public PedidoDTO registrar(String diaId, PedidoEntradaDTO entrada) {
        PedidoConferido pedido = validation.validar(entrada == null ? new PedidoEntradaDTO() : entrada);

        Long idDia = IdRotaFormato.interpretar(diaId).orElseThrow(DiaNaoEncontradoException::new);
        DiaModel dia = guard.validar(idDia.toString());

        List<ItemPedidoModel> itens = itensDoCardapio(pedido.itens());
        BigDecimal total = itens.stream()
                .map(ItemPedidoModel::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(pedido.total()) != 0) {
            throw new BusinessException(MensagensPedido.PRECO_ALTERADO);
        }

        int numero = repository.proximoNumero(dia.getId());
        LancamentoDTO venda = lancamentoService.registrarVenda(
                dia.getId().toString(), venda(pedido, total, numero), OrigemLancamento.PEDIDO);

        PedidoModel gravado = new PedidoModel();
        gravado.setDiaId(dia.getId());
        gravado.setNumero(numero);
        gravado.setLancamentoId(venda.getId());
        gravado.setCliente(pedido.cliente());
        gravado.setTelefone(pedido.telefone());
        gravado.setObservacao(pedido.observacao());
        gravado.setRegistradoEm(OffsetDateTime.parse(venda.getRegistradoEm()));
        repository.inserir(gravado);
        repository.inserirItens(gravado.getId(), itens);
        gravado.setItens(itens);

        return mapper.toDto(gravado, venda);
    }

    /**
     * Leitura de um pedido, para a reimpressão. Ordem do contrato: dia (sem trava e sem a
     * guarda, para valer também em dia encerrado), pedido naquele dia e venda ligada,
     * todos na mesma transação somente de leitura com REPEATABLE_READ, para que o pedido
     * e o cancelado sejam do mesmo instante.
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PedidoDTO buscar(String diaId, String pedidoId) {
        Long idDia = IdRotaFormato.interpretar(diaId).orElseThrow(DiaNaoEncontradoException::new);
        DiaModel dia = diaRepository.buscarPorId(idDia).orElseThrow(DiaNaoEncontradoException::new);

        PedidoModel pedido = IdRotaFormato.interpretar(pedidoId)
                .flatMap(id -> repository.buscarPorIdNoDia(id, dia.getId()))
                .orElseThrow(PedidoNaoEncontradoException::new);

        return mapper.toDto(pedido, vendaLigada(pedido, dia.getId()));
    }

    /**
     * Lista do dia. O dia é lido sem trava e sem a guarda, para valer também em dia
     * encerrado; o estado do dia, os pedidos e os itens são lidos na mesma transação
     * somente de leitura com REPEATABLE_READ, para serem do mesmo instante. Os itens de
     * todos os pedidos vêm numa segunda consulta, sem uma consulta por pedido.
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PedidosDiaDTO listar(String diaId) {
        Long idDia = IdRotaFormato.interpretar(diaId).orElseThrow(DiaNaoEncontradoException::new);
        DiaModel dia = diaRepository.buscarPorId(idDia).orElseThrow(DiaNaoEncontradoException::new);

        List<IPedidoRepository.PedidoComVenda> pedidos = repository.listarPorDia(dia.getId());
        List<ItemPedidoModel> itens = pedidos.isEmpty()
                ? List.of()
                : repository.listarItensPorPedidos(pedidos.stream().map(p -> p.pedido().getId()).toList());
        return mapper.toDto(dia, pedidos, itens);
    }

    /**
     * Cancelamento. Ordem do contrato: dia (formato e existência), guarda (trava a linha
     * do dia e confere que é o dia em andamento), pedido naquele dia, venda ligada ainda
     * não estornada e o estorno da movimentação, que participa desta transação. Como a
     * trava do dia já está com esta transação, as recusas internas do estorno não ocorrem;
     * se ocorrerem, a transação é desfeita.
     */
    @Override
    @Transactional
    public PedidoDTO cancelar(String diaId, String pedidoId) {
        Long idDia = IdRotaFormato.interpretar(diaId).orElseThrow(DiaNaoEncontradoException::new);
        diaRepository.buscarPorId(idDia).orElseThrow(DiaNaoEncontradoException::new);
        DiaModel dia = guard.validar(idDia.toString());

        PedidoModel pedido = IdRotaFormato.interpretar(pedidoId)
                .flatMap(id -> repository.buscarPorIdNoDia(id, dia.getId()))
                .orElseThrow(PedidoNaoEncontradoException::new);
        LancamentoModel venda = vendaLigada(pedido, dia.getId());
        if (venda.getEstornadoEm() != null) {
            throw new BusinessException(MensagensPedido.PEDIDO_JA_CANCELADO);
        }

        lancamentoService.estornar(dia.getId().toString(), String.valueOf(pedido.getLancamentoId()));

        PedidoModel cancelado = repository.buscarPorIdNoDia(pedido.getId(), dia.getId())
                .orElseThrow(() -> new IllegalStateException("Pedido ausente depois do estorno: " + pedido.getId()));
        return mapper.toDto(cancelado, vendaLigada(cancelado, dia.getId()));
    }

    private LancamentoModel vendaLigada(PedidoModel pedido, Long diaId) {
        return lancamentoRepository.buscarPorIdNoDia(pedido.getLancamentoId(), diaId)
                .orElseThrow(() -> new IllegalStateException(
                        "Venda ligada ausente no pedido " + pedido.getId()));
    }

    /**
     * Nome e preço de cada item, do cardápio, na ordem do corpo. Item inexistente ou
     * inativo recusa o pedido inteiro.
     */
    private List<ItemPedidoModel> itensDoCardapio(List<ItemConferido> conferidos) {
        Map<Long, ItemCardapioModel> cardapio = cardapioRepository
                .listarPorIdsParaPedido(conferidos.stream().map(ItemConferido::itemCardapioId).toList())
                .stream()
                .collect(Collectors.toMap(ItemCardapioModel::getId, Function.identity()));
        List<ItemPedidoModel> itens = new ArrayList<>();
        for (ItemConferido conferido : conferidos) {
            ItemCardapioModel doCardapio = cardapio.get(conferido.itemCardapioId());
            if (doCardapio == null || !doCardapio.isAtivo()) {
                throw new FieldValidationException("itens", MensagensPedido.ITEM_INDISPONIVEL);
            }
            ItemPedidoModel item = new ItemPedidoModel();
            item.setItemCardapioId(doCardapio.getId());
            item.setNome(doCardapio.getNome());
            item.setPrecoUnitario(doCardapio.getPreco());
            item.setQuantidade(conferido.quantidade());
            itens.add(item);
        }
        return itens;
    }

    private LancamentoDTO venda(PedidoConferido pedido, BigDecimal total, int numero) {
        LancamentoDTO venda = new LancamentoDTO();
        venda.setTipo(LancamentoTipo.VENDA.name());
        venda.setValor(total.toPlainString());
        venda.setCanal(pedido.canal().name());
        venda.setFormaPagamento(pedido.formaPagamento().name());
        venda.setValorRecebido(pedido.valorRecebido() == null ? null : pedido.valorRecebido().toPlainString());
        venda.setDescricao("Pedido " + numero + ", " + pedido.cliente());
        return venda;
    }
}
