package br.com.beneditofogao.business.lancamento;

import br.com.beneditofogao.business.dia.DiaLancamentoGuard;
import br.com.beneditofogao.business.dia.DiaModel;
import br.com.beneditofogao.core.services.GenericService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service("businessLancamentoService")
public class LancamentoService
        extends GenericService<LancamentoModel, LancamentoDTO, ILancamentoRepository>
        implements ILancamentoService {

    private final LancamentoMapper mapper;
    private final ILancamentoValidation validation;
    private final DiaLancamentoGuard guard;
    private final Clock relogio;

    public LancamentoService(ILancamentoRepository repository, LancamentoMapper mapper,
                             ILancamentoValidation validation, DiaLancamentoGuard guard,
                             Clock relogio) {
        super(repository, "Lançamento");
        this.mapper = mapper;
        this.validation = validation;
        this.guard = guard;
        this.relogio = relogio;
    }

    @Override
    @Transactional
    public LancamentoDTO registrarVenda(String diaId, LancamentoDTO entrada) {
        LancamentoDTO dados = entrada == null ? new LancamentoDTO() : entrada;
        validation.validar(dados);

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
        lancamento.setOrigem(OrigemLancamento.MANUAL);
        lancamento.setRegistradoEm(OffsetDateTime.now(relogio).withNano(0));

        return mapper.toDto(repository.inserir(lancamento));
    }

    @Override
    protected LancamentoDTO toDTO(LancamentoModel entity) {
        return mapper.toDto(entity);
    }
}
