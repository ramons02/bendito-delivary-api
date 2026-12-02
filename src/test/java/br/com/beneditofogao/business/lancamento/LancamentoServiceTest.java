package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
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
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

class LancamentoServiceTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Clock RELOGIO =
            Clock.fixed(Instant.parse("2026-11-30T15:35:09Z"), FUSO);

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
    }

    @Test
    void gravaVendaComHorarioDoRelogioEOrigemManual() {
        DiaModel dia = dia(17L);
        when(guard.validar("17")).thenReturn(dia);
        when(repository.inserir(any())).thenAnswer(invocacao -> {
            LancamentoModel lancamento = invocacao.getArgument(0);
            lancamento.setId(4821L);
            lancamento.setAtivo(true);
            return lancamento;
        });

        LancamentoDTO resposta = service.registrarVenda("17", venda(" 32.50 ", "  Marmita grande  "));

        ArgumentCaptor<LancamentoModel> captor = ArgumentCaptor.forClass(LancamentoModel.class);
        verify(repository).inserir(captor.capture());
        LancamentoModel gravado = captor.getValue();

        assertEquals(17L, gravado.getDiaId());
        assertEquals(LancamentoTipo.VENDA, gravado.getTipo());
        assertEquals(new BigDecimal("32.50"), gravado.getValor());
        assertEquals(CanalVenda.WHATSAPP_BALCAO, gravado.getCanal());
        assertEquals(FormaPagamento.DINHEIRO, gravado.getFormaPagamento());
        assertEquals("Marmita grande", gravado.getDescricao());
        assertEquals(OrigemLancamento.MANUAL, gravado.getOrigem());
        assertEquals(OffsetDateTime.parse("2026-11-30T12:35:09-03:00"), gravado.getRegistradoEm());

        assertEquals(4821L, resposta.getId());
        assertEquals(17L, resposta.getDiaId());
        assertEquals("VENDA", resposta.getTipo());
        assertEquals("32.50", resposta.getValor());
        assertEquals("WHATSAPP_BALCAO", resposta.getCanal());
        assertEquals("DINHEIRO", resposta.getFormaPagamento());
        assertEquals("Marmita grande", resposta.getDescricao());
        assertEquals("MANUAL", resposta.getOrigem());
        assertEquals("2026-11-30T12:35:09-03:00", resposta.getRegistradoEm());
    }

    @Test
    void segueAOrdemDosCamposDaGuardaEDaGravacao() {
        when(guard.validar("17")).thenReturn(dia(17L));
        when(repository.inserir(any())).thenAnswer(invocacao -> invocacao.getArgument(0));

        service.registrarVenda("17", venda("32.50", "Marmita grande"));

        InOrder ordem = inOrder(validation, guard, repository);
        ordem.verify(validation).validarVenda(any(LancamentoDTO.class));
        ordem.verify(guard).validar("17");
        ordem.verify(repository).inserir(any(LancamentoModel.class));
    }

    @Test
    void naoChamaAGuardaQuandoOsCamposSaoInvalidos() {
        LancamentoDTO venda = venda("0.00", null);

        FieldValidationException erro = assertThrows(FieldValidationException.class,
                () -> service.registrarVenda("17", venda));

        assertEquals("valor", erro.getField());
        verify(guard, never()).validar(any());
        verify(repository, never()).inserir(any());
    }

    @Test
    void naoGravaQuandoAGuardaRecusaODia() {
        when(guard.validar("17")).thenThrow(new BusinessException(DiaMensagens.DIA_ENCERRADO));

        BusinessException erro = assertThrows(BusinessException.class,
                () -> service.registrarVenda("17", venda("32.50", null)));

        assertEquals(DiaMensagens.DIA_ENCERRADO, erro.getMessage());
        verify(repository, never()).inserir(any());
    }

    @Test
    void recusaCorpoAusenteComOCampoTipo() {
        FieldValidationException erro = assertThrows(FieldValidationException.class,
                () -> service.registrarVenda("17", null));

        assertEquals("tipo", erro.getField());
        verify(guard, never()).validar(any());
        verify(repository, never()).inserir(any());
    }

    @Test
    void descricaoSoComEspacosEVaziaSaoGravadasComoAusentes() {
        when(guard.validar("17")).thenReturn(dia(17L));
        when(repository.inserir(any())).thenAnswer(invocacao -> invocacao.getArgument(0));

        service.registrarVenda("17", venda("32.50", "   "));

        ArgumentCaptor<LancamentoModel> captor = ArgumentCaptor.forClass(LancamentoModel.class);
        verify(repository).inserir(captor.capture());
        assertNull(captor.getValue().getDescricao());
    }

    @Test
    void recusaTipoSaida() {
        LancamentoDTO venda = venda("32.50", null);
        venda.setTipo("SAIDA");

        FieldValidationException erro = assertThrows(FieldValidationException.class,
                () -> service.registrarVenda("17", venda));

        assertEquals("tipo", erro.getField());
        verify(guard, never()).validar(any());
    }

    private DiaModel dia(Long id) {
        DiaModel dia = new DiaModel();
        dia.setId(id);
        return dia;
    }

    private LancamentoDTO venda(String valor, String descricao) {
        LancamentoDTO venda = new LancamentoDTO();
        venda.setTipo("VENDA");
        venda.setValor(valor);
        venda.setCanal("WHATSAPP_BALCAO");
        venda.setFormaPagamento("DINHEIRO");
        venda.setValorRecebido(valor);
        venda.setDescricao(descricao);
        return venda;
    }
}
