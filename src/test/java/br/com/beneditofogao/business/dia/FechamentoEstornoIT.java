package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

class FechamentoEstornoIT extends DiaIntegrationTestBase {

    @Test
    void vendaEmDinheiroEstornadaFicaForaDoEsperado() {
        DiaDTO dia = diaDoExemplo();
        Long venda = idDe(registrarVenda(dia.getId(), "20.00", "DINHEIRO"));
        estornar(dia.getId(), venda);

        ResponseEntity<Map> resposta = conferir(corpo("diaId", dia.getId().toString(), "valorContado", "55"));

        assertEquals("55.00", resposta.getBody().get("valorEsperado"));
        assertEquals("EXATO", resposta.getBody().get("situacao"));
    }

    @Test
    void esperadoNegativoComContadoZeroDaSobra() {
        DiaDTO dia = criarDiaAtual();
        Long venda = idDe(registrarVenda(dia.getId(), "45.00", "DINHEIRO"));
        registrarSaida(dia.getId(), "45.00", "COMPRA_INSUMOS", "GAVETA");
        estornar(dia.getId(), venda);
        String id = dia.getId().toString();

        ResponseEntity<Map> conferencia = conferir(corpo("diaId", id, "valorContado", "0"));
        assertEquals("-45.00", conferencia.getBody().get("valorEsperado"));
        assertEquals("45.00", conferencia.getBody().get("diferenca"));
        assertEquals("SOBRA", conferencia.getBody().get("situacao"));

        assertEquals(200, encerrarCom(corpo("diaId", id, "valorContado", "0", "valorEsperado", "-45.00"))
                .getStatusCode().value());
        assertEquals(List.of("0.00", "-45.00", "0.00", "45.00"), valoresConferenciaDoDia(dia.getId()));
    }

    @Test
    void estornoDeDinheiroEntreConferenciaEConfirmacaoDesatualiza() {
        DiaDTO dia = criarDiaAtual();
        Long venda = idDe(registrarVenda(dia.getId(), "30.00", "DINHEIRO"));
        String id = dia.getId().toString();
        conferir(corpo("diaId", id, "valorContado", "30"));

        estornar(dia.getId(), venda);
        ResponseEntity<Map> resposta = encerrarCom(corpo("diaId", id, "valorContado", "30", "valorEsperado", "30"));

        assertEquals(422, resposta.getStatusCode().value());
        assertEquals(FechamentoMensagens.CONFERENCIA_DESATUALIZADA, resposta.getBody().get("mensagem"));
    }

    @Test
    void diaSoComEstornosTemEsperadoIgualAoTrocoEEncerra() {
        DiaDTO dia = criarDiaAtual();
        estornar(dia.getId(), idDe(registrarVenda(dia.getId(), "40.00", "DINHEIRO")));
        String id = dia.getId().toString();

        ResponseEntity<Map> conferencia = conferir(corpo("diaId", id, "valorContado", "20", "trocoInicial", "20"));
        assertEquals("20.00", conferencia.getBody().get("valorEsperado"));
        assertEquals("EXATO", conferencia.getBody().get("situacao"));

        assertEquals(200, encerrarCom(corpo("diaId", id, "valorContado", "20", "trocoInicial", "20",
                "valorEsperado", "20.00")).getStatusCode().value());
    }
}
