package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.core.exceptions.BusinessException;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

class DiaImutabilidadeIT extends DiaIntegrationTestBase {

    @Autowired
    RequestMappingHandlerMapping mapeamentos;

    @Autowired
    DiaLancamentoGuard guard;

    @Test
    void oRecursoDoDiaSoExpoeLeituraEEncerramento() {
        Map<RequestMappingInfo, ?> rotasDoDia = mapeamentos.getHandlerMethods().entrySet().stream()
                .filter(entrada -> entrada.getKey().getPatternValues().stream()
                        // Lançamentos e pedidos são recursos próprios dentro do dia, com
                        // as regras de escrita deles; aqui conta só o recurso do dia.
                        .anyMatch(padrao -> padrao.startsWith("/api/v1/dias")
                                && !padrao.contains("/lancamentos")
                                && !padrao.contains("/pedidos")))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

        Set<String> padroes = rotasDoDia.keySet().stream()
                .flatMap(info -> info.getPatternValues().stream())
                .collect(Collectors.toSet());
        // O resumo da HU-006 é só leitura e entra na lista como GET. A conferência da
        // HU-008 é POST por levar o valor contado no corpo, mas só lê e nunca grava. O
        // detalhe do dia encerrado da HU-010 é só leitura e entra como GET, assim como as
        // duas exportações em CSV da HU-011 e a relação de itens vendidos, também só leitura.
        assertEquals(Set.of("/api/v1/dias/atual", "/api/v1/dias/atual/encerrar",
                "/api/v1/dias/atual/conferir", "/api/v1/dias/encerrados", "/api/v1/dias/{diaId}/resumo",
                "/api/v1/dias/{diaId}/detalhe", "/api/v1/dias/encerrados/exportacao",
                "/api/v1/dias/{diaId}/exportacao", "/api/v1/dias/{diaId}/itens-vendidos"),
                padroes);

        for (Map.Entry<RequestMappingInfo, ?> rota : rotasDoDia.entrySet()) {
            Set<RequestMethod> metodos = rota.getKey().getMethodsCondition().getMethods();
            assertTrue(metodos.stream().allMatch(m -> m == RequestMethod.GET || m == RequestMethod.POST),
                    "rota de escrita inesperada: " + rota.getKey());
            if (metodos.contains(RequestMethod.POST)) {
                assertTrue(Set.of("/api/v1/dias/atual/encerrar", "/api/v1/dias/atual/conferir")
                                .containsAll(rota.getKey().getPatternValues()),
                        "os unicos POST do dia devem ser o encerramento e a conferencia, que so le");
            }
        }
    }

    @Test
    void osValoresDoDiaEncerradoNaoMudamDepoisDasTentativasDeEscrita() {
        DiaDTO dia = criarDiaAtual();
        Long venda = lancar(dia.getId(), "VENDA", "100.00");
        lancar(dia.getId(), "SAIDA", "25.00");
        encerrar(dia.getId().toString());

        DiaDTO antes = historico().getBody().itens().get(0);
        assertNotNull(antes);

        assertThrows(BusinessException.class, () -> guardarTentativaDeEscrita(dia.getId()));
        var segundaTentativa = encerrarComErro(dia.getId().toString());
        assertEquals(422, segundaTentativa.getStatusCode().value());
        var tentativaDeEstorno = estornar(dia.getId(), venda);
        assertEquals(422, tentativaDeEstorno.getStatusCode().value());
        assertEquals(DiaMensagens.DIA_ENCERRADO, tentativaDeEstorno.getBody().get("mensagem"));

        DiaDTO depois = historico().getBody().itens().get(0);
        assertEquals(antes.getId(), depois.getId());
        assertEquals(antes.getDataInicio(), depois.getDataInicio());
        assertEquals(antes.getHoraInicio(), depois.getHoraInicio());
        assertEquals(antes.getEncerradoEm(), depois.getEncerradoEm());
        assertEquals(antes.getTotalLancamentos(), depois.getTotalLancamentos());
        assertEquals(antes.getTotalEntradas(), depois.getTotalEntradas());
        assertEquals(antes.getTotalDespesas(), depois.getTotalDespesas());
        assertEquals(antes.getTotalSangrias(), depois.getTotalSangrias());
        assertEquals(antes.getResultado(), depois.getResultado());
        assertEquals("100.00", depois.getTotalEntradas());
        assertEquals("25.00", depois.getTotalDespesas());
        assertEquals("75.00", depois.getResultado());
        assertEquals(2L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM lancamento WHERE dia_id = ?", Long.class, dia.getId()));
        assertEquals(0L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM lancamento WHERE dia_id = ? AND estornado_em IS NOT NULL",
                Long.class, dia.getId()));
    }

    private void guardarTentativaDeEscrita(Long diaId) {
        // A guarda e a mesma que as rotas de lancamento das HU-003, HU-005 e HU-007 vao usar.
        guard.validar(diaId.toString());
    }
}
