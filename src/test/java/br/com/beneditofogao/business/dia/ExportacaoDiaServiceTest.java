package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.business.lancamento.ILancamentoRepository;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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

    ExportacaoDiaService service;

    @BeforeEach
    void preparar() {
        service = new ExportacaoDiaService(diaRepository, validation, resumoRepository, detalheRepository,
                lancamentoRepository, new ExportacaoCsvMapper(Clock.system(ZoneId.of("America/Sao_Paulo"))));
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
}
