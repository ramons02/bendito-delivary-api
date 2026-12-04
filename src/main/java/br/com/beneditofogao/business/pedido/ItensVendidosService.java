package br.com.beneditofogao.business.pedido;

import br.com.beneditofogao.business.dia.DiaNaoEncontradoException;
import br.com.beneditofogao.business.dia.IDiaRepository;
import br.com.beneditofogao.business.dia.IdRotaFormato;
import java.math.BigDecimal;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Relação de itens vendidos de um dia. O SQL agrupa e soma; a ordem é feita aqui, para
 * não depender da collation do banco de cada ambiente: quantidade decrescente, depois o
 * nome em português sem diferenciar maiúsculas nem acentos e, por fim, o código do texto.
 *
 * <p>Os dois métodos abrem a transação somente de leitura com REPEATABLE_READ quando são o
 * ponto de entrada. Chamado pelo detalhe ou pela exportação, {@link #listarPorDia} entra
 * na transação deles. A chamada de {@link #obterDoDia} a {@link #listarPorDia} é interna,
 * não passa pelo proxy e fica coberta pela transação de {@link #obterDoDia}.
 */
@Service
public class ItensVendidosService implements IItensVendidosService {

    private final IItensVendidosRepository repository;
    private final IDiaRepository diaRepository;
    private final ItensVendidosMapper mapper;

    public ItensVendidosService(IItensVendidosRepository repository, IDiaRepository diaRepository,
                                ItensVendidosMapper mapper) {
        this.repository = repository;
        this.diaRepository = diaRepository;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public RelacaoItensVendidos listarPorDia(Long diaId) {
        List<ItemVendido> itens = new ArrayList<>(repository.listarPorDia(diaId));
        itens.sort(ordem());

        int quantidadeTotal = 0;
        BigDecimal valorTotal = BigDecimal.ZERO;
        for (ItemVendido item : itens) {
            quantidadeTotal += item.quantidade();
            valorTotal = valorTotal.add(item.valor());
        }
        return new RelacaoItensVendidos(itens, quantidadeTotal, valorTotal);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ItensVendidosDTO obterDoDia(String diaId) {
        Long id = IdRotaFormato.interpretar(diaId).orElseThrow(DiaNaoEncontradoException::new);
        diaRepository.buscarPorId(id).orElseThrow(DiaNaoEncontradoException::new);
        return mapper.toDto(id, listarPorDia(id));
    }

    /** Um Collator novo a cada leitura, porque ele não é seguro entre threads. */
    private static Comparator<ItemVendido> ordem() {
        Collator collator = Collator.getInstance(Locale.of("pt", "BR"));
        collator.setStrength(Collator.PRIMARY);
        return Comparator.comparingInt(ItemVendido::quantidade).reversed()
                .thenComparing(ItemVendido::nome, collator)
                .thenComparing(ItemVendido::nome);
    }
}
