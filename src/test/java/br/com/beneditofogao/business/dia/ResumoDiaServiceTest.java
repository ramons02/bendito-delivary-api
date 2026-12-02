package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.business.lancamento.FormaPagamento;
import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ResumoDiaServiceTest {

    @Mock IDiaRepository diaRepository;
    @Mock IResumoDiaRepository repository;

    IDiaValidation validation;
    ResumoDiaService service;

    @BeforeEach
    void preparar() {
        validation = spy(new DiaValidation());
        service = new ResumoDiaService(diaRepository, repository, validation, new ResumoDiaMapper());
    }

    private static DiaModel dia(Long id, EstadoDia estado) {
        DiaModel dia = new DiaModel();
        dia.setId(id);
        dia.setDataInicio(LocalDate.of(2026, 12, 1));
        dia.setHoraInicio(LocalTime.of(8, 15));
        dia.setEstado(estado);
        dia.setAtivo(true);
        return dia;
    }

    private static BigDecimal v(String valor) {
        return new BigDecimal(valor);
    }

    private static ResumoDiaTotais totais(String dinheiro, String pix, String credito, String debito,
                                          String voucher, String online, String despesas,
                                          String sangrias, String saidasDaGaveta) {
        Map<FormaPagamento, BigDecimal> porForma = new EnumMap<>(FormaPagamento.class);
        porForma.put(FormaPagamento.PIX, v(pix));
        porForma.put(FormaPagamento.CARTAO_CREDITO, v(credito));
        porForma.put(FormaPagamento.CARTAO_DEBITO, v(debito));
        porForma.put(FormaPagamento.VOUCHER_VR, v(voucher));
        porForma.put(FormaPagamento.PAGO_ONLINE_APP, v(online));
        BigDecimal entradas = v(dinheiro);
        for (BigDecimal valor : porForma.values()) {
            entradas = entradas.add(valor);
        }
        return new ResumoDiaTotais(v(dinheiro), porForma, entradas, v(despesas), v(sangrias),
                v(saidasDaGaveta));
    }

    private ResumoDiaDTO resumoCom(ResumoDiaTotais totais) {
        when(diaRepository.buscarPorId(17L)).thenReturn(Optional.of(dia(17L, EstadoDia.EM_ANDAMENTO)));
        when(repository.somarTotais(17L)).thenReturn(totais);
        return service.obterResumo("17");
    }

    @Test
    void calculaOsTotaisDoExemploDoContrato() {
        ResumoDiaDTO resumo = resumoCom(
                totais("100.00", "50.00", "30.00", "20.00", "10.00", "40.00", "50.00", "15.00", "45.00"));

        assertEquals(17L, resumo.diaId());
        assertEquals("EM_ANDAMENTO", resumo.estado());
        assertEquals("2026-12-01", resumo.dataInicio());
        assertEquals("08:15:00", resumo.horaInicio());
        assertEquals("100.00", resumo.vendasEmDinheiro());
        assertEquals("45.00", resumo.saidasDaGaveta());
        assertEquals("55.00", resumo.dinheiroEmGaveta());
        assertEquals("150.00", resumo.recebimentosDigitais());
        assertEquals("250.00", resumo.totalEntradas());
        assertEquals("50.00", resumo.despesas());
        assertEquals("15.00", resumo.sangrias());
        assertEquals("200.00", resumo.resultado());
        assertFalse(resumo.dinheiroEmGavetaNegativo());
        assertFalse(resumo.resultadoNegativo());
        assertEquals(List.of(
                new FormaPagamentoTotalDTO("PIX", "50.00"),
                new FormaPagamentoTotalDTO("CARTAO_CREDITO", "30.00"),
                new FormaPagamentoTotalDTO("CARTAO_DEBITO", "20.00"),
                new FormaPagamentoTotalDTO("VOUCHER_VR", "10.00"),
                new FormaPagamentoTotalDTO("PAGO_ONLINE_APP", "40.00")), resumo.porFormaPagamento());
    }

    @Test
    void asRelacoesDoContratoValem() {
        ResumoDiaDTO resumo = resumoCom(
                totais("12.34", "0.01", "99999.99", "3.33", "0.00", "7.77", "8.88", "1.11", "5.55"));

        BigDecimal somaFormas = resumo.porFormaPagamento().stream()
                .map(item -> v(item.total())).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(v(resumo.recebimentosDigitais()), somaFormas);
        assertEquals(v(resumo.totalEntradas()),
                v(resumo.vendasEmDinheiro()).add(v(resumo.recebimentosDigitais())));
        assertEquals(v(resumo.dinheiroEmGaveta()),
                v(resumo.vendasEmDinheiro()).subtract(v(resumo.saidasDaGaveta())));
        assertEquals(v(resumo.resultado()), v(resumo.totalEntradas()).subtract(v(resumo.despesas())));
        assertEquals("100023.44", resumo.totalEntradas());
        assertEquals("6.79", resumo.dinheiroEmGaveta());
        assertEquals("100014.56", resumo.resultado());
    }

    @Test
    void dinheiroEmGavetaNegativoLigaOIndicador() {
        ResumoDiaDTO resumo = resumoCom(
                totais("10.00", "0", "0", "0", "0", "0", "50.00", "0", "50.00"));

        assertEquals("-40.00", resumo.dinheiroEmGaveta());
        assertTrue(resumo.dinheiroEmGavetaNegativo());
        assertEquals("-40.00", resumo.resultado());
        assertTrue(resumo.resultadoNegativo());
    }

    @Test
    void resultadoNegativoSemGavetaNegativa() {
        ResumoDiaDTO resumo = resumoCom(
                totais("0", "10.00", "0", "0", "0", "0", "30.00", "0", "0"));

        assertEquals("0.00", resumo.dinheiroEmGaveta());
        assertFalse(resumo.dinheiroEmGavetaNegativo());
        assertEquals("-20.00", resumo.resultado());
        assertTrue(resumo.resultadoNegativo());
    }

    @Test
    void zeroExatoNaoLigaIndicador() {
        ResumoDiaDTO resumo = resumoCom(
                totais("30.00", "0", "0", "0", "0", "0", "30.00", "0", "30.00"));

        assertEquals("0.00", resumo.dinheiroEmGaveta());
        assertEquals("0.00", resumo.resultado());
        assertFalse(resumo.dinheiroEmGavetaNegativo());
        assertFalse(resumo.resultadoNegativo());
    }

    @Test
    void sangriaReduzAGavetaSemEntrarNoResultado() {
        ResumoDiaDTO resumo = resumoCom(
                totais("100.00", "0", "0", "0", "0", "0", "0", "40.00", "40.00"));

        assertEquals("60.00", resumo.dinheiroEmGaveta());
        assertEquals("100.00", resumo.resultado());
        assertEquals("40.00", resumo.sangrias());
        assertEquals("0.00", resumo.despesas());
    }

    @Test
    void diaSemLancamentosSaiTudoZerado() {
        ResumoDiaDTO resumo = resumoCom(totais("0", "0", "0", "0", "0", "0", "0", "0", "0"));

        for (String valor : List.of(resumo.vendasEmDinheiro(), resumo.saidasDaGaveta(),
                resumo.dinheiroEmGaveta(), resumo.recebimentosDigitais(), resumo.totalEntradas(),
                resumo.despesas(), resumo.sangrias(), resumo.resultado())) {
            assertEquals("0.00", valor);
        }
        assertEquals(5, resumo.porFormaPagamento().size());
        resumo.porFormaPagamento().forEach(item -> assertEquals("0.00", item.total()));
        assertFalse(resumo.dinheiroEmGavetaNegativo());
        assertFalse(resumo.resultadoNegativo());
    }

    @Test
    void diaEncerradoERespondidoNormalmente() {
        when(diaRepository.buscarPorId(9L)).thenReturn(Optional.of(dia(9L, EstadoDia.ENCERRADO)));
        when(repository.somarTotais(9L))
                .thenReturn(totais("5.00", "0", "0", "0", "0", "0", "0", "0", "0"));

        ResumoDiaDTO resumo = service.obterResumo("9");

        assertEquals("ENCERRADO", resumo.estado());
        assertEquals("5.00", resumo.totalEntradas());
    }

    @Test
    void zerosAEsquerdaSaoOMesmoDia() {
        when(diaRepository.buscarPorId(17L)).thenReturn(Optional.of(dia(17L, EstadoDia.EM_ANDAMENTO)));
        when(repository.somarTotais(17L))
                .thenReturn(totais("0", "0", "0", "0", "0", "0", "0", "0", "0"));

        assertEquals(17L, service.obterResumo("017").diaId());
    }

    @Test
    void diaInexistenteEDiaNaoEncontrado() {
        when(diaRepository.buscarPorId(404L)).thenReturn(Optional.empty());

        EntidadeNaoEncontradaException erro = assertThrows(EntidadeNaoEncontradaException.class,
                () -> service.obterResumo("404"));

        assertEquals("Dia não encontrado.", erro.getMessage());
        verifyNoInteractions(repository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "atual", "+17", "-1", " 17", "17 ", "١٧", "1.5", "",
            "99999999999999999999"})
    void formatoInvalidoEDiaNaoEncontrado(String diaId) {
        EntidadeNaoEncontradaException erro = assertThrows(EntidadeNaoEncontradaException.class,
                () -> service.obterResumo(diaId));

        assertEquals("Dia não encontrado.", erro.getMessage());
        verify(diaRepository, never()).buscarPorId(any());
        verifyNoInteractions(repository);
    }

    @Test
    void diaIdNuloEDiaNaoEncontrado() {
        assertThrows(EntidadeNaoEncontradaException.class, () -> service.obterResumo(null));
        verifyNoInteractions(repository);
    }

    @Test
    void usaAInterpretacaoDaValidacaoDoModuloDia() {
        when(diaRepository.buscarPorId(17L)).thenReturn(Optional.of(dia(17L, EstadoDia.EM_ANDAMENTO)));
        when(repository.somarTotais(17L))
                .thenReturn(totais("0", "0", "0", "0", "0", "0", "0", "0", "0"));

        service.obterResumo("17");

        verify(validation).interpretarDiaId("17");
    }

    @Test
    void naoGravaNemCriaDia() {
        resumoCom(totais("1.00", "0", "0", "0", "0", "0", "0", "0", "0"));

        verify(diaRepository, never()).salvar(any());
        verify(diaRepository, never()).inserirNovoDia(any());
        verify(diaRepository, never()).encerrar(any());
        verify(diaRepository, never()).buscarEmAndamentoParaAtualizacao();
    }
}
