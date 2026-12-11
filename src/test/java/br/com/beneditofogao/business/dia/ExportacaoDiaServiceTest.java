package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.business.lancamento.ILancamentoRepository;
import br.com.beneditofogao.business.pedido.IItensVendidosService;
import br.com.beneditofogao.business.pedido.ItemVendido;
import br.com.beneditofogao.business.pedido.ItensVendidosService;
import br.com.beneditofogao.business.pedido.RelacaoItensVendidos;
import br.com.beneditofogao.business.lancamento.CanalVenda;
import br.com.beneditofogao.business.lancamento.FormaPagamento;
import br.com.beneditofogao.business.lancamento.LancamentoModel;
import br.com.beneditofogao.business.lancamento.LancamentoTipo;
import br.com.beneditofogao.core.exceptions.BusinessException;
import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@ExtendWith(MockitoExtension.class)
class ExportacaoDiaServiceTest {

    @Mock IDiaRepository diaRepository;
    @Mock IHistoricoValidation validation;
    @Mock IResumoDiaRepository resumoRepository;
    @Mock IDetalheDiaRepository detalheRepository;
    @Mock ILancamentoRepository lancamentoRepository;
    @Mock IItensVendidosService itensVendidosService;

    ExportacaoDiaService service;

    @BeforeEach
    void preparar() {
        service = new ExportacaoDiaService(diaRepository, validation, resumoRepository, detalheRepository,
                lancamentoRepository, itensVendidosService, new ExportacaoCsvMapper(Clock.system(ZoneId.of("America/Sao_Paulo"))));
    }

    private static IDiaRepository.DiaComResumo encerrado(long id, String data, String entradas, String despesas,
                                                        String sangrias, String diferenca) {
        DiaModel dia = new DiaModel();
        dia.setId(id);
        dia.setDataInicio(LocalDate.parse(data));
        dia.setHoraInicio(LocalTime.of(8, 0));
        dia.setEstado(EstadoDia.ENCERRADO);
        dia.setEncerradoEm(OffsetDateTime.parse(data + "T22:00:00-03:00"));
        if (diferenca != null) {
            dia.setTrocoInicial(new BigDecimal("10.00"));
            dia.setValorEsperado(new BigDecimal("100.00"));
            dia.setValorContado(new BigDecimal("100.00").add(new BigDecimal(diferenca)));
            dia.setDiferenca(new BigDecimal(diferenca));
        }
        BigDecimal e = new BigDecimal(entradas);
        BigDecimal d = new BigDecimal(despesas);
        return new IDiaRepository.DiaComResumo(dia,
                new DiaResumo(3, e, d, new BigDecimal(sangrias), e.subtract(d)));
    }

    private static String texto(ArquivoCsv arquivo) {
        return new String(arquivo.conteudo(), StandardCharsets.UTF_8);
    }

    @Test
    void validaOPeriodoAntesDeLerESomaOTotalComDecimaisExatos() {
        PeriodoFiltro filtro = new PeriodoFiltro(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31));
        when(validation.interpretar("2026-03-01", "2026-03-31")).thenReturn(filtro);
        when(diaRepository.listarEncerradosComResumo(filtro)).thenReturn(List.of(
                encerrado(3, "2026-03-03", "0.10", "0.00", "0.00", "0.00"),
                encerrado(2, "2026-03-02", "0.20", "0.05", "0.01", "-1.50"),
                encerrado(1, "2026-03-01", "1234.70", "34.20", "10.00", null)));

        ArquivoCsv arquivo = service.exportarLista("2026-03-01", "2026-03-31");

        InOrder ordem = inOrder(validation, diaRepository);
        ordem.verify(validation).interpretar("2026-03-01", "2026-03-31");
        ordem.verify(diaRepository).listarEncerradosComResumo(filtro);
        assertEquals("caixas-bendito-fogao.csv", arquivo.nome());
        String csv = texto(arquivo);
        assertTrue(csv.startsWith("﻿Data;"), csv);
        assertTrue(csv.endsWith("Total do período (3 dias);;;;1235,00;34,25;10,01;1200,75;;;;\r\n"), csv);
        assertTrue(csv.contains("\r\n03/03/2026;"), csv);
        assertTrue(csv.contains("01/03/2026;08:00;22:00;;1234,70;34,20;10,00;1200,50;;;;Sem conferência\r\n"), csv);
        assertTrue(csv.indexOf("03/03/2026") < csv.indexOf("02/03/2026"));
        assertTrue(csv.indexOf("02/03/2026") < csv.indexOf("01/03/2026"));
    }

    @Test
    void periodoSemDiasDevolveCabecalhoETotalZerado() {
        when(validation.interpretar(null, null)).thenReturn(PeriodoFiltro.semFiltro());
        when(diaRepository.listarEncerradosComResumo(PeriodoFiltro.semFiltro())).thenReturn(List.of());

        String csv = texto(service.exportarLista(null, null));

        assertEquals(2, csv.split("\r\n").length);
        assertTrue(csv.endsWith("Total do período (0 dias);;;;0,00;0,00;0,00;0,00;;;;\r\n"), csv);
    }

    @Test
    void periodoInvalidoNaoLeORepositorio() {
        when(validation.interpretar("x", null)).thenThrow(new FieldValidationException("dataInicial", "recusa"));

        assertThrows(FieldValidationException.class, () -> service.exportarLista("x", null));

        verifyNoInteractions(diaRepository, resumoRepository, detalheRepository, lancamentoRepository);
    }

    @Test
    void exportarListaAbreTransacaoSomenteLeituraRepeatableRead() throws Exception {
        Method metodo = ExportacaoDiaService.class.getMethod("exportarLista", String.class, String.class);
        Transactional transacao = metodo.getAnnotation(Transactional.class);
        assertTrue(transacao.readOnly());
        assertEquals(Isolation.REPEATABLE_READ, transacao.isolation());
        assertEquals(Propagation.REQUIRED, transacao.propagation());
    }

    // Detalhe de um dia (exportarDetalhe).

    private static DiaModel dia(Long id, EstadoDia estado) {
        DiaModel dia = new DiaModel();
        dia.setId(id);
        dia.setDataInicio(LocalDate.of(2026, 3, 11));
        dia.setHoraInicio(LocalTime.of(8, 0));
        dia.setEstado(estado);
        if (estado == EstadoDia.ENCERRADO) {
            dia.setEncerradoEm(OffsetDateTime.parse("2026-03-11T22:10:00-03:00"));
        }
        return dia;
    }

    private static LancamentoModel vendaEstornada() {
        LancamentoModel m = new LancamentoModel();
        m.setTipo(LancamentoTipo.VENDA);
        m.setValor(new BigDecimal("20.00"));
        m.setCanal(CanalVenda.WHATSAPP_BALCAO);
        m.setFormaPagamento(FormaPagamento.PIX);
        m.setRegistradoEm(OffsetDateTime.parse("2026-03-11T14:10:00-03:00"));
        m.setEstornadoEm(OffsetDateTime.parse("2026-03-12T00:20:00-03:00"));
        return m;
    }

    private void diaEncerradoComLeituras(Long id) {
        when(diaRepository.buscarPorId(id)).thenReturn(Optional.of(dia(id, EstadoDia.ENCERRADO)));
        when(resumoRepository.somarTotais(id)).thenReturn(new ResumoDiaTotais(BigDecimal.ZERO, Map.of(),
                new BigDecimal("320.00"), new BigDecimal("40.00"), new BigDecimal("30.00"), BigDecimal.ZERO));
        when(detalheRepository.buscarFechamento(id)).thenReturn(new FechamentoValores(new BigDecimal("50.00"),
                new BigDecimal("236.00"), new BigDecimal("231.00"), new BigDecimal("-5.00")));
        when(lancamentoRepository.listarPorDia(id)).thenReturn(List.of(vendaEstornada()));
        when(itensVendidosService.listarPorDia(id)).thenReturn(RelacaoItensVendidos.vazia());
    }

    @Test
    void detalheLeNaOrdemEMontaOArquivoComONomeDaData() {
        diaEncerradoComLeituras(17L);

        ArquivoCsv arquivo = service.exportarDetalhe("17");

        InOrder ordem = inOrder(diaRepository, resumoRepository, detalheRepository, lancamentoRepository,
                itensVendidosService);
        ordem.verify(diaRepository).buscarPorId(17L);
        ordem.verify(resumoRepository).somarTotais(17L);
        ordem.verify(detalheRepository).buscarFechamento(17L);
        ordem.verify(lancamentoRepository).listarPorDia(17L);
        ordem.verify(itensVendidosService).listarPorDia(17L);
        assertEquals("caixa-11-03-2026.csv", arquivo.nome());
        String csv = texto(arquivo);
        assertTrue(csv.startsWith("\uFEFFResumo do dia\r\nData;11/03/2026\r\n"), csv);
        assertTrue(csv.contains("\r\nResultado do dia;280,00\r\n"), csv);
        assertTrue(csv.contains("\r\nSituação;Falta\r\n\r\nHorário;"), csv);
        assertTrue(csv.endsWith("14:10;Venda;\"\";WhatsApp/Balcão;PIX;20,00;Estornada;12/03/2026 às 00:20\r\n"),
                csv);
        verifyNoInteractions(validation);
    }

    @Test
    void relacaoDeItensVendidosSaiNoBlocoNaOrdemRecebida() {
        diaEncerradoComLeituras(17L);
        when(itensVendidosService.listarPorDia(17L)).thenReturn(new RelacaoItensVendidos(List.of(
                new ItemVendido("Marmita grande", 2, new BigDecimal("56")),
                new ItemVendido("Água", 1, new BigDecimal("4.00"))), 3, new BigDecimal("60.00")));

        String csv = texto(service.exportarDetalhe("17"));

        assertTrue(csv.contains("\r\nSituação;Falta\r\n\r\nItens vendidos\r\nItem;Quantidade;Valor\r\n"
                + "\"Marmita grande\";2;56,00\r\n\"Água\";1;4,00\r\n\r\nHorário;"), csv);
    }

    @Test
    void relacaoVaziaNaoTemBlocoDeItensVendidos() {
        diaEncerradoComLeituras(17L);

        String csv = texto(service.exportarDetalhe("17"));

        assertFalse(csv.contains("Itens vendidos"), csv);
    }

    @Test
    void relacaoDeItensVendidosParticipaDaTransacaoDaExportacao() throws Exception {
        Transactional relacao = ItensVendidosService.class.getMethod("listarPorDia", Long.class)
                .getAnnotation(Transactional.class);

        assertEquals(Propagation.REQUIRED, relacao.propagation());
        assertEquals(Isolation.REPEATABLE_READ, relacao.isolation());
    }

    @Test
    void zerosAEsquerdaValemOMesmoDia() {
        diaEncerradoComLeituras(17L);

        assertEquals("caixa-11-03-2026.csv", service.exportarDetalhe("017").nome());
    }

    @ParameterizedTest
    @ValueSource(strings = {"+17", "-1", " 17", "17 ", "", "\u0661\u0667", "abc", "99999999999999999999"})
    void identificadorInvalidoEDiaNaoEncontradoSemNenhumaLeitura(String diaId) {
        EntidadeNaoEncontradaException erro = assertThrows(EntidadeNaoEncontradaException.class,
                () -> service.exportarDetalhe(diaId));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, erro.getMessage());
        verifyNoInteractions(diaRepository, resumoRepository, detalheRepository, lancamentoRepository, validation,
                itensVendidosService);
    }

    @Test
    void diaInexistenteEDiaNaoEncontradoSemOutraLeitura() {
        when(diaRepository.buscarPorId(99L)).thenReturn(Optional.empty());

        EntidadeNaoEncontradaException erro = assertThrows(EntidadeNaoEncontradaException.class,
                () -> service.exportarDetalhe("99"));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, erro.getMessage());
        verifyNoInteractions(resumoRepository, detalheRepository, lancamentoRepository, itensVendidosService);
    }

    @Test
    void diaEmAndamentoERecusadoComAMensagemDoDetalhe() {
        when(diaRepository.buscarPorId(18L)).thenReturn(Optional.of(dia(18L, EstadoDia.EM_ANDAMENTO)));

        BusinessException erro = assertThrows(BusinessException.class, () -> service.exportarDetalhe("18"));

        assertEquals(DiaMensagens.DIA_NAO_ENCERRADO, erro.getMessage());
        verifyNoInteractions(resumoRepository, detalheRepository, lancamentoRepository, itensVendidosService);
    }

    @Test
    void exportarDetalheAbreTransacaoSomenteLeituraRepeatableRead() throws Exception {
        Method metodo = ExportacaoDiaService.class.getMethod("exportarDetalhe", String.class);
        Transactional transacao = metodo.getAnnotation(Transactional.class);
        assertTrue(transacao.readOnly());
        assertEquals(Isolation.REPEATABLE_READ, transacao.isolation());
        assertEquals(Propagation.REQUIRED, transacao.propagation());
    }
}
