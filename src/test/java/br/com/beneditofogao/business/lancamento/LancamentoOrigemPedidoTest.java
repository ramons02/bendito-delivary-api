package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.business.dia.DiaLancamentoGuard;
import br.com.beneditofogao.business.dia.DiaMensagens;
import br.com.beneditofogao.business.dia.DiaModel;
import br.com.beneditofogao.business.dia.IDiaRepository;
import br.com.beneditofogao.core.exceptions.BusinessException;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.annotation.Transactional;

/** A sobrecarga de registrarVenda com a origem, usada pelo pedido. */
class LancamentoOrigemPedidoTest {

    private static final Clock RELOGIO =
            Clock.fixed(Instant.parse("2026-12-01T15:35:09Z"), ZoneId.of("America/Sao_Paulo"));

    private ILancamentoRepository repository;
    private DiaLancamentoGuard guard;
    private LancamentoValidation validation;
    private LancamentoService service;

    @BeforeEach
    void preparar() {
        repository = mock(ILancamentoRepository.class);
        guard = mock(DiaLancamentoGuard.class);
        validation = spy(new LancamentoValidation());
        service = new LancamentoService(repository, new LancamentoMapper(), validation, guard, RELOGIO,
                mock(IDiaRepository.class));
        DiaModel dia = new DiaModel();
        dia.setId(17L);
        when(guard.validar("17")).thenReturn(dia);
        when(repository.inserir(any())).thenAnswer(invocacao -> {
            LancamentoModel lancamento = invocacao.getArgument(0);
            lancamento.setId(4821L);
            return lancamento;
        });
    }

    @Test
    void comOrigemPedidoGravaPedido() {
        LancamentoDTO resposta = service.registrarVenda("17", venda("64.00", "100.00"), OrigemLancamento.PEDIDO);

        LancamentoModel gravado = gravado();
        assertEquals(OrigemLancamento.PEDIDO, gravado.getOrigem());
        assertEquals(new BigDecimal("64.00"), gravado.getValor());
        assertEquals(new BigDecimal("100.00"), gravado.getValorRecebido());
        assertEquals(new BigDecimal("36.00"), gravado.getTroco());
        assertEquals("Pedido 4, Maria", gravado.getDescricao());
        assertEquals(OffsetDateTime.parse("2026-12-01T12:35:09-03:00"), gravado.getRegistradoEm());
        assertEquals("PEDIDO", resposta.getOrigem());
    }

    @Test
    void aVersaoDeDoisArgumentosContinuaGravandoManual() {
        service.registrarVenda("17", venda("64.00", "100.00"));

        assertEquals(OrigemLancamento.MANUAL, gravado().getOrigem());
    }

    @Test
    void comOrigemManualExplicitaGravaManual() {
        service.registrarVenda("17", venda("64.00", "100.00"), OrigemLancamento.MANUAL);

        assertEquals(OrigemLancamento.MANUAL, gravado().getOrigem());
    }

    @Test
    void asDuasAplicamAMesmaValidacaoAntesDaGuarda() {
        FieldValidationException comOrigem = assertThrows(FieldValidationException.class,
                () -> service.registrarVenda("17", venda("64.00", "50.00"), OrigemLancamento.PEDIDO));
        FieldValidationException semOrigem = assertThrows(FieldValidationException.class,
                () -> service.registrarVenda("17", venda("64.00", "50.00")));

        assertEquals(MensagensLancamento.VALOR_RECEBIDO_MENOR_QUE_VENDA, comOrigem.getMessage());
        assertEquals(semOrigem.getMessage(), comOrigem.getMessage());
        verify(guard, never()).validar(any());
        verify(repository, never()).inserir(any());
    }

    @Test
    void asDuasAplicamAMesmaGuarda() {
        when(guard.validar("18")).thenThrow(new BusinessException(DiaMensagens.DIA_ENCERRADO));

        BusinessException comOrigem = assertThrows(BusinessException.class,
                () -> service.registrarVenda("18", venda("64.00", "100.00"), OrigemLancamento.PEDIDO));
        BusinessException semOrigem = assertThrows(BusinessException.class,
                () -> service.registrarVenda("18", venda("64.00", "100.00")));

        assertEquals(DiaMensagens.DIA_ENCERRADO, comOrigem.getMessage());
        assertEquals(semOrigem.getMessage(), comOrigem.getMessage());
        verify(repository, never()).inserir(any());
    }

    @Test
    void foraDeDinheiroNaoHaTrocoNasDuas() {
        LancamentoDTO pix = venda("64.00", null);
        pix.setFormaPagamento("PIX");

        service.registrarVenda("17", pix, OrigemLancamento.PEDIDO);

        LancamentoModel gravado = gravado();
        assertEquals(null, gravado.getValorRecebido());
        assertEquals(null, gravado.getTroco());
    }

    @Test
    void asDuasAssinaturasSaoTransacionais() throws NoSuchMethodException {
        Method dois = LancamentoService.class.getMethod("registrarVenda", String.class, LancamentoDTO.class);
        Method tres = LancamentoService.class.getMethod("registrarVenda", String.class, LancamentoDTO.class,
                OrigemLancamento.class);

        assertEquals(true, dois.isAnnotationPresent(Transactional.class));
        assertEquals(true, tres.isAnnotationPresent(Transactional.class));
    }

    private LancamentoModel gravado() {
        ArgumentCaptor<LancamentoModel> captor = ArgumentCaptor.forClass(LancamentoModel.class);
        verify(repository).inserir(captor.capture());
        return captor.getValue();
    }

    private LancamentoDTO venda(String valor, String recebido) {
        LancamentoDTO venda = new LancamentoDTO();
        venda.setTipo("VENDA");
        venda.setValor(valor);
        venda.setCanal("WHATSAPP_BALCAO");
        venda.setFormaPagamento("DINHEIRO");
        venda.setValorRecebido(recebido);
        venda.setDescricao("Pedido 4, Maria");
        return venda;
    }
}
