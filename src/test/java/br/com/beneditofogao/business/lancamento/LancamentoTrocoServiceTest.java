package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.business.dia.DiaLancamentoGuard;
import br.com.beneditofogao.business.dia.DiaMensagens;
import br.com.beneditofogao.business.dia.DiaModel;
import br.com.beneditofogao.business.dia.IDiaRepository;
import br.com.beneditofogao.core.exceptions.BusinessException;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class LancamentoTrocoServiceTest {

    private static final Clock RELOGIO =
            Clock.fixed(Instant.parse("2026-12-01T15:35:09Z"), ZoneId.of("America/Sao_Paulo"));

    private ILancamentoRepository repository;
    private DiaLancamentoGuard guard;
    private LancamentoService service;

    @BeforeEach
    void preparar() {
        repository = mock(ILancamentoRepository.class);
        guard = mock(DiaLancamentoGuard.class);
        service = new LancamentoService(repository, new LancamentoMapper(), new LancamentoValidation(),
                guard, RELOGIO, mock(IDiaRepository.class));
        DiaModel dia = new DiaModel();
        dia.setId(17L);
        when(guard.validar("17")).thenReturn(dia);
        when(repository.inserir(any())).thenAnswer(invocacao -> invocacao.getArgument(0));
    }

    @Test
    void calculaOTrocoEmDecimalExato() {
        LancamentoDTO resposta = service.registrarVenda("17", venda("32.50", "DINHEIRO", "100.00"));

        LancamentoModel gravado = gravado();
        assertEquals(new BigDecimal("100.00"), gravado.getValorRecebido());
        assertEquals(new BigDecimal("67.50"), gravado.getTroco());
        assertEquals("100.00", resposta.getValorRecebido());
        assertEquals("67.50", resposta.getTroco());
    }

    @Test
    void aparaOsEspacosDoRecebidoAntesDoCalculo() {
        service.registrarVenda("17", venda("32.50", "DINHEIRO", "  50.00 "));

        assertEquals(new BigDecimal("50.00"), gravado().getValorRecebido());
        assertEquals(new BigDecimal("17.50"), gravado().getTroco());
    }

    @Test
    void recebidoIgualAoValorGravaTrocoZero() {
        LancamentoDTO resposta = service.registrarVenda("17", venda("32.50", "DINHEIRO", "32.50"));

        assertEquals(0, BigDecimal.ZERO.compareTo(gravado().getTroco()));
        assertEquals("0.00", resposta.getTroco());
    }

    @Test
    void foraDeDinheiroORecebidoEOTrocoFicamNulos() {
        LancamentoDTO resposta = service.registrarVenda("17", venda("32.50", "PIX", null));

        assertNull(gravado().getValorRecebido());
        assertNull(gravado().getTroco());
        assertNull(resposta.getValorRecebido());
        assertNull(resposta.getTroco());
    }

    @Test
    void oTrocoEnviadoPelaTelaEIgnorado() {
        LancamentoDTO entrada = venda("32.50", "DINHEIRO", "50.00");
        entrada.setTroco("999.99");

        service.registrarVenda("17", entrada);

        assertEquals(new BigDecimal("17.50"), gravado().getTroco());
    }

    @Test
    void naoGravaQuandoAValidacaoDoRecebidoRecusa() {
        assertThrows(FieldValidationException.class,
                () -> service.registrarVenda("17", venda("32.50", "DINHEIRO", "10.00")));

        verify(guard, never()).validar(any());
        verify(repository, never()).inserir(any());
    }

    @Test
    void naoGravaQuandoAGuardaRecusaODia() {
        when(guard.validar("17")).thenThrow(new BusinessException(DiaMensagens.DIA_ENCERRADO));

        assertThrows(BusinessException.class,
                () -> service.registrarVenda("17", venda("32.50", "DINHEIRO", "50.00")));

        verify(repository, never()).inserir(any());
    }

    private LancamentoModel gravado() {
        ArgumentCaptor<LancamentoModel> captor = ArgumentCaptor.forClass(LancamentoModel.class);
        verify(repository).inserir(captor.capture());
        return captor.getValue();
    }

    private LancamentoDTO venda(String valor, String forma, String recebido) {
        LancamentoDTO venda = new LancamentoDTO();
        venda.setTipo("VENDA");
        venda.setValor(valor);
        venda.setCanal("WHATSAPP_BALCAO");
        venda.setFormaPagamento(forma);
        venda.setValorRecebido(recebido);
        return venda;
    }
}
