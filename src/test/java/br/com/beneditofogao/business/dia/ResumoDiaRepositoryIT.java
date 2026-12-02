package br.com.beneditofogao.business.dia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.beneditofogao.business.lancamento.FormaPagamento;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Somas do resumo do dia lidas do PostgreSQL real, uma de cada vez, para provar
 * que cada condição pega só o que deve.
 */
class ResumoDiaRepositoryIT extends DiaIntegrationTestBase {

    @Autowired
    IResumoDiaRepository repository;

    private Long inserirVenda(Long diaId, String valor, String forma) {
        boolean dinheiro = "DINHEIRO".equals(forma);
        return inserirVenda(diaId, valor, forma, dinheiro ? valor : null, dinheiro ? "0" : null);
    }

    private Long inserirVenda(Long diaId, String valor, String forma, String recebido, String troco) {
        return jdbc.queryForObject("""
                INSERT INTO lancamento
                    (dia_id, tipo, valor, canal, forma_pagamento, origem,
                     registrado_em, data_hora_criacao, valor_recebido, troco, ativo)
                VALUES (?, 'VENDA', ?::numeric, 'WHATSAPP_BALCAO', ?, 'MANUAL',
                        now(), now(), ?::numeric, ?::numeric, true)
                RETURNING id
                """, Long.class, diaId, valor, forma, recebido, troco);
    }

    private static void igual(String esperado, BigDecimal valor) {
        assertEquals(0, new BigDecimal(esperado).compareTo(valor), "esperado " + esperado + ", veio " + valor);
    }

    @Test
    void diaSemLancamentoSomaZeroEmTudo() {
        Long dia = criarDiaAtual().getId();

        ResumoDiaTotais totais = repository.somarTotais(dia);

        igual("0", totais.vendasEmDinheiro());
        igual("0", totais.totalEntradas());
        igual("0", totais.despesas());
        igual("0", totais.sangrias());
        igual("0", totais.saidasDaGaveta());
        for (FormaPagamento forma : ResumoDiaRepositoryImpl.FORMAS_DIGITAIS) {
            igual("0", totais.totalDaForma(forma));
        }
    }

    @Test
    void vendasEmDinheiroSoSomamODinheiro() {
        Long dia = criarDiaAtual().getId();
        inserirVenda(dia, "10.50", "DINHEIRO");
        inserirVenda(dia, "7.00", "PIX");

        igual("10.50", repository.somarTotais(dia).vendasEmDinheiro());
    }

    @Test
    void cadaFormaDigitalTemSuaPropriaSoma() {
        Long dia = criarDiaAtual().getId();
        inserirVenda(dia, "1.00", "PIX");
        inserirVenda(dia, "2.00", "CARTAO_CREDITO");
        inserirVenda(dia, "3.00", "CARTAO_DEBITO");
        inserirVenda(dia, "4.00", "VOUCHER_VR");
        inserirVenda(dia, "5.00", "PAGO_ONLINE_APP");
        inserirVenda(dia, "6.00", "PIX");
        inserirVenda(dia, "100.00", "DINHEIRO");

        ResumoDiaTotais totais = repository.somarTotais(dia);

        igual("7.00", totais.totalDaForma(FormaPagamento.PIX));
        igual("2.00", totais.totalDaForma(FormaPagamento.CARTAO_CREDITO));
        igual("3.00", totais.totalDaForma(FormaPagamento.CARTAO_DEBITO));
        igual("4.00", totais.totalDaForma(FormaPagamento.VOUCHER_VR));
        igual("5.00", totais.totalDaForma(FormaPagamento.PAGO_ONLINE_APP));
        igual("121.00", totais.totalEntradas());
    }

    @Test
    void despesasSangriasESaidasDaGavetaSaoSomasSeparadas() {
        Long dia = criarDiaAtual().getId();
        lancarSaida(dia, "30.00", "PAGAMENTO_MOTOBOY", "GAVETA");
        lancarSaida(dia, "20.00", "COMPRA_INSUMOS", "CONTA_PIX");
        lancarSaida(dia, "15.00", "SANGRIA", "GAVETA");

        ResumoDiaTotais totais = repository.somarTotais(dia);

        igual("50.00", totais.despesas());
        igual("15.00", totais.sangrias());
        igual("45.00", totais.saidasDaGaveta());
        igual("0", totais.totalEntradas());
    }

    @Test
    void lancamentosDeOutroDiaFicamDeFora() {
        Long dia = criarDiaAtual().getId();
        inserirVenda(dia, "10.00", "DINHEIRO");
        lancarSaida(dia, "1.00", "SANGRIA", "GAVETA");
        encerrar(dia.toString());
        Long novo = criarDiaAtual().getId();
        inserirVenda(novo, "99.00", "PIX");
        lancarSaida(novo, "5.00", "OUTRAS_DESPESAS", "GAVETA");

        ResumoDiaTotais anterior = repository.somarTotais(dia);
        ResumoDiaTotais atual = repository.somarTotais(novo);

        igual("10.00", anterior.totalEntradas());
        igual("0", anterior.despesas());
        igual("1.00", anterior.sangrias());
        igual("99.00", atual.totalEntradas());
        igual("0", atual.vendasEmDinheiro());
        igual("5.00", atual.despesas());
        igual("0", atual.sangrias());
    }

    @Test
    void valorRecebidoETrocoNaoEntramNaSoma() {
        Long dia = criarDiaAtual().getId();
        inserirVenda(dia, "80.00", "DINHEIRO", "100.00", "20.00");

        ResumoDiaTotais totais = repository.somarTotais(dia);

        igual("80.00", totais.vendasEmDinheiro());
        igual("80.00", totais.totalEntradas());
    }

    @Test
    void muitosLancamentosNoTetoNaoPerdemPrecisao() {
        Long dia = criarDiaAtual().getId();
        for (int i = 0; i < 300; i++) {
            inserirVenda(dia, "99999.99", "DINHEIRO");
            inserirVenda(dia, "99999.99", "PAGO_ONLINE_APP");
        }

        ResumoDiaTotais totais = repository.somarTotais(dia);

        igual("29999997.00", totais.vendasEmDinheiro());
        igual("29999997.00", totais.totalDaForma(FormaPagamento.PAGO_ONLINE_APP));
        igual("59999994.00", totais.totalEntradas());
        assertEquals("59999994.00", ResumoDiaMapper.texto(totais.totalEntradas()));
    }

    @Test
    void somasSaemComDuasCasas() {
        Long dia = criarDiaAtual().getId();
        inserirVenda(dia, "0.10", "DINHEIRO");
        inserirVenda(dia, "0.20", "DINHEIRO");

        BigDecimal soma = repository.somarTotais(dia).vendasEmDinheiro();

        assertEquals(new BigDecimal("0.30"), soma);
        assertEquals("0.30", ResumoDiaMapper.texto(soma));
    }

    @Test
    void oIndiceDeLancamentoPorDiaExiste() {
        String definicao = jdbc.queryForObject("""
                SELECT indexdef FROM pg_indexes
                WHERE tablename = 'lancamento' AND indexname = 'idx_lancamento_dia'
                """, String.class);
        Integer versao = jdbc.queryForObject("""
                SELECT COUNT(*) FROM flyway_schema_history WHERE version = '7' AND success
                """, Integer.class);

        assertTrue(definicao.contains("(dia_id)"), definicao);
        assertEquals(1, versao);
    }
}
