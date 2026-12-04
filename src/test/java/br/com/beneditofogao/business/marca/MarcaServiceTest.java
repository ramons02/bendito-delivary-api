package br.com.beneditofogao.business.marca;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.business.sessao.SessaoAtiva;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.lang.reflect.Method;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;

/** Identidade da marca sem banco: salvar com e sem logo, restaurar e logs (HU-024, História 4). */
@ExtendWith(MockitoExtension.class)
class MarcaServiceTest {

    private static final SessaoAtiva SESSAO = new SessaoAtiva(70L, 7L, "teste1", 1000);
    private static final String LOGO_BASE64 = Base64.getEncoder().encodeToString(MarcaValidationTest.PNG);

    @Mock IMarcaRepository repository;

    private MarcaService service;
    private ListAppender<ILoggingEvent> logs;

    @BeforeEach
    void preparar() {
        service = new MarcaService(repository, new MarcaValidation());
        logs = new ListAppender<>();
        logs.start();
        logDoServico().addAppender(logs);
    }

    @AfterEach
    void soltarLog() {
        logDoServico().detachAppender(logs);
    }

    private static Logger logDoServico() {
        return (Logger) LoggerFactory.getLogger(MarcaService.class);
    }

    private static MarcaModel gravada(Integer logoVersao) {
        MarcaModel marca = new MarcaModel();
        marca.setNome("Casa da Ana");
        marca.setLema("Comida de verdade");
        marca.setWhatsapp1("91988887777");
        marca.setCor("ERVA");
        marca.setLogoVersao(logoVersao);
        return marca;
    }

    private static MarcaRequest pedido(String logo) {
        return new MarcaRequest(" Casa da Ana ", "Comida de verdade", "(91) 98888-7777", "", "@CasaDaAna", "erva",
                logo);
    }

    @Test
    void lerDevolveADtoDaLinha() {
        when(repository.ler()).thenReturn(MarcaPadrao.modelo());

        assertEquals(new MarcaDTO("Bendito Fogão", "Feito no dia, feito com amor!", "62994007655", "62993239352",
                "benditofogaocaseiro2026", "LARANJA", null), service.ler());
    }

    @Test
    void lerLogoRepassaORepositorio() {
        LogoMarca logo = new LogoMarca(MarcaValidationTest.PNG, "image/png");
        when(repository.lerLogo()).thenReturn(Optional.of(logo));

        assertEquals(Optional.of(logo), service.lerLogo());
    }

    @Test
    void salvarSemLogoGravaOModeloNormalizadoEMantemAImagem() {
        when(repository.ler()).thenReturn(gravada(3));
        ArgumentCaptor<MarcaModel> modelo = ArgumentCaptor.forClass(MarcaModel.class);

        MarcaDTO resposta = service.salvar(SESSAO, pedido(null));

        verify(repository).salvar(modelo.capture(), isNull());
        assertEquals("Casa da Ana", modelo.getValue().getNome());
        assertEquals("91988887777", modelo.getValue().getWhatsapp1());
        assertNull(modelo.getValue().getWhatsapp2());
        assertEquals("casadaana", modelo.getValue().getInstagram());
        assertEquals("ERVA", modelo.getValue().getCor());
        assertEquals(Integer.valueOf(3), resposta.logoVersao());
        assertEquals("Casa da Ana", resposta.nome());
    }

    @Test
    void salvarComLogoGravaAImagemDecodificadaEOTipo() {
        when(repository.ler()).thenReturn(gravada(4));

        MarcaDTO resposta = service.salvar(SESSAO, pedido(LOGO_BASE64));

        verify(repository).salvar(any(MarcaModel.class), eq(new LogoMarca(MarcaValidationTest.PNG, "image/png")));
        assertEquals(Integer.valueOf(4), resposta.logoVersao());
    }

    @Test
    void recusaNaoGravaNemRegistra() {
        MarcaRequest semNome = new MarcaRequest("", "Lema", null, null, null, "ERVA", LOGO_BASE64);

        assertThrows(FieldValidationException.class, () -> service.salvar(SESSAO, semNome));

        verify(repository, never()).salvar(any(), any());
        verify(repository, never()).ler();
        assertTrue(logs.list.isEmpty());
    }

    @Test
    void restaurarGravaOPadraoERespondeOPadrao() {
        when(repository.ler()).thenReturn(MarcaPadrao.modelo());

        MarcaDTO resposta = service.restaurar(SESSAO);

        InOrder ordem = inOrder(repository);
        ordem.verify(repository).restaurar();
        ordem.verify(repository).ler();
        assertEquals(new MarcaDTO(MarcaPadrao.NOME, MarcaPadrao.LEMA, MarcaPadrao.WHATSAPP1, MarcaPadrao.WHATSAPP2,
                MarcaPadrao.INSTAGRAM, MarcaPadrao.COR, null), resposta);
    }

    @Test
    void logsLevamSoONumeroDaContaSemImagemNemCampos() {
        when(repository.ler()).thenReturn(gravada(1));

        service.salvar(SESSAO, pedido(LOGO_BASE64));
        service.restaurar(SESSAO);

        List<String> mensagens = logs.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
        assertEquals(List.of("Identidade da marca salva pela conta 7.", "Identidade da marca restaurada pela conta 7."),
                mensagens);
        for (ILoggingEvent evento : logs.list) {
            String texto = evento.getFormattedMessage();
            assertFalse(texto.contains(LOGO_BASE64));
            assertFalse(texto.contains("Casa da Ana"));
            assertFalse(texto.contains("teste1"));
        }
    }

    @Test
    void escritasAbremTransacaoELeiturasSaoSoDeLeitura() throws Exception {
        Method salvar = MarcaService.class.getMethod("salvar", SessaoAtiva.class, MarcaRequest.class);
        Method restaurar = MarcaService.class.getMethod("restaurar", SessaoAtiva.class);
        Method ler = MarcaService.class.getMethod("ler");

        assertFalse(salvar.getAnnotation(Transactional.class).readOnly());
        assertFalse(restaurar.getAnnotation(Transactional.class).readOnly());
        assertTrue(ler.getAnnotation(Transactional.class).readOnly());
    }
}
