package br.com.beneditofogao.business.lancamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.business.dia.DiaLancamentoGuard;
import br.com.beneditofogao.business.dia.DiaMensagens;
import br.com.beneditofogao.business.dia.DiaModel;
import br.com.beneditofogao.business.dia.IDiaRepository;
import br.com.beneditofogao.core.exceptions.BusinessException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.dao.DataIntegrityViolationException;

class LancamentoSaidaServiceTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-01T15:35:09Z"), FUSO);

    private ILancamentoRepository repository;
    private DiaLancamentoGuard guard;
    private LancamentoValidation validation;
    private LancamentoService service;

    @BeforeEach
    void preparar() {
        repository = mock(ILancamentoRepository.class);
        guard = mock(DiaLancamentoGuard.class);
        validation = spy(new LancamentoValidation());
        service = spy(new LancamentoService(repository, new LancamentoMapper(), validation, guard, RELOGIO,
                mock(IDiaRepository.class)));
        DiaModel dia = new DiaModel();
        dia.setId(17L);
        when(guard.validar("17")).thenReturn(dia);
        when(repository.inserir(any())).thenAnswer(invocacao -> {
            LancamentoModel lancamento = invocacao.getArgument(0);
            lancamento.setId(4822L);
            lancamento.setAtivo(true);
            return lancamento;
        });
    }

    @Test
    void gravaASaidaComOHorarioDoRelogioEOrigemManual() {
        LancamentoDTO resposta = service.registrar("17",
                saida(" 60.00 ", "PAGAMENTO_MOTOBOY", "CONTA_PIX", "  Diária  "));

        LancamentoModel gravado = gravado();
        assertEquals(17L, gravado.getDiaId());
        assertEquals(LancamentoTipo.SAIDA, gravado.getTipo());
        assertEquals(new BigDecimal("60.00"), gravado.getValor());
        assertEquals(CategoriaSaida.PAGAMENTO_MOTOBOY, gravado.getCategoria());
        assertEquals(OrigemRecurso.CONTA_PIX, gravado.getOrigemRecurso());
        assertEquals("Diária", gravado.getDescricao());
        assertEquals(OrigemLancamento.MANUAL, gravado.getOrigem());
        assertEquals(OffsetDateTime.now(RELOGIO), gravado.getRegistradoEm());
        assertNull(gravado.getCanal());
        assertNull(gravado.getFormaPagamento());
        assertNull(gravado.getValorRecebido());
        assertNull(gravado.getTroco());

        assertEquals("SAIDA", resposta.getTipo());
        assertEquals("60.00", resposta.getValor());
        assertEquals("PAGAMENTO_MOTOBOY", resposta.getCategoria());
        assertEquals("CONTA_PIX", resposta.getOrigemRecurso());
        assertNull(resposta.getCanal());
        assertNull(resposta.getFormaPagamento());
        assertNull(resposta.getValorRecebido());
        assertNull(resposta.getTroco());
    }

    @Test
    void descricaoVaziaOuSoComEspacosEGravadaComoAusente() {
        service.registrar("17", saida("60.00", "COMPRA_INSUMOS", "GAVETA", "   "));
        assertNull(gravado().getDescricao());
    }

    @Test
    void sangriaSemOrigemVaziaOuSoComEspacosEGravadaComGaveta() {
        for (String ausente : new String[] {null, "", "   "}) {
            preparar();
            service.registrar("17", saida("100.00", "SANGRIA", ausente, null));
            assertEquals(OrigemRecurso.GAVETA, gravado().getOrigemRecurso(), String.valueOf(ausente));
        }
    }

    @Test
    void registrarConfereOsCamposDepoisAGuardaEDepoisGrava() {
        service.registrar("17", saida("60.00", "OUTRAS_DESPESAS", "GAVETA", null));

        InOrder ordem = inOrder(validation, guard, repository);
        ordem.verify(validation).validar(any(LancamentoDTO.class));
        ordem.verify(guard).validar("17");
        ordem.verify(repository).inserir(any(LancamentoModel.class));
    }

    @Test
    void naoGravaQuandoAGuardaRecusaODia() {
        when(guard.validar("17")).thenThrow(new BusinessException(DiaMensagens.DIA_ENCERRADO));

        assertThrows(BusinessException.class,
                () -> service.registrar("17", saida("60.00", "OUTRAS_DESPESAS", "GAVETA", null)));

        verify(repository, never()).inserir(any());
    }

    @Test
    void naoConsultaODinheiroEmGaveta() {
        service.registrar("17", saida("99999.99", "COMPRA_EMERGENCIAL", "GAVETA", null));

        verify(repository).inserir(any(LancamentoModel.class));
        verifyNoMoreInteractions(repository);
    }

    @Test
    void falhaNaGravacaoEPropagadaSemResultado() {
        doThrow(new DataIntegrityViolationException("falha")).when(repository).inserir(any());

        assertThrows(DataIntegrityViolationException.class,
                () -> service.registrar("17", saida("60.00", "COMPRA_INSUMOS", "GAVETA", null)));
    }

    @Test
    void despachaAVendaParaRegistrarVendaEASaidaParaRegistrarSaida() {
        LancamentoDTO venda = new LancamentoDTO();
        venda.setTipo("VENDA");
        venda.setValor("32.50");
        venda.setCanal("IFOOD");
        venda.setFormaPagamento("PIX");
        service.registrar("17", venda);
        verify(service).registrarVenda("17", venda);
        verify(service, never()).registrarSaida(any(), any());

        LancamentoDTO saida = saida("60.00", "COMPRA_INSUMOS", "GAVETA", null);
        service.registrar("17", saida);
        verify(service).registrarSaida("17", saida);
    }

    private LancamentoModel gravado() {
        ArgumentCaptor<LancamentoModel> captor = ArgumentCaptor.forClass(LancamentoModel.class);
        verify(repository).inserir(captor.capture());
        return captor.getValue();
    }

    private LancamentoDTO saida(String valor, String categoria, String origemRecurso, String descricao) {
        LancamentoDTO saida = new LancamentoDTO();
        saida.setTipo("SAIDA");
        saida.setValor(valor);
        saida.setCategoria(categoria);
        saida.setOrigemRecurso(origemRecurso);
        saida.setDescricao(descricao);
        return saida;
    }
}
