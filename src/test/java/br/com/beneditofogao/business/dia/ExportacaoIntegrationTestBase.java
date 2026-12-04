package br.com.beneditofogao.business.dia;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;

/**
 * Apoio das classes de ponta a ponta da exportação em CSV (HU-011): massa com
 * horários fixos inserida direto no banco, os pedidos às duas rotas e a leitura do
 * corpo como texto.
 */
abstract class ExportacaoIntegrationTestBase extends DiaIntegrationTestBase {

    protected static final String BOM = "﻿";
    protected static final String CRLF = "\r\n";
    protected static final String EXPORTACAO_LISTA = "/api/v1/dias/encerrados/exportacao";

    /** Dia encerrado com os quatro valores do fechamento informados; nulos deixam o dia sem conferência. */
    protected Long diaEncerrado(String data, String hora, String encerradoEm, String troco, String esperado,
                                String contado, String diferenca) {
        return jdbc.queryForObject("""
                INSERT INTO dia (data_inicio, hora_inicio, estado, encerrado_em, data_hora_criacao, ativo,
                                 troco_inicial, valor_esperado, valor_contado, diferenca)
                VALUES (?::date, ?::time, 'ENCERRADO', ?::timestamptz, now(), true,
                        ?::numeric, ?::numeric, ?::numeric, ?::numeric)
                RETURNING id
                """, Long.class, data, hora, encerradoEm, troco, esperado, contado, diferenca);
    }

    /** Venda com o momento do registro informado; em dinheiro, com o valor recebido e o troco. */
    protected Long venda(Long diaId, String registradoEm, String valor, String canal, String forma,
                         String descricao, String valorRecebido) {
        boolean dinheiro = "DINHEIRO".equals(forma);
        String recebido = dinheiro ? (valorRecebido == null ? valor : valorRecebido) : null;
        return jdbc.queryForObject("""
                INSERT INTO lancamento (dia_id, tipo, valor, canal, forma_pagamento, descricao, origem,
                                        registrado_em, data_hora_criacao, valor_recebido, troco, ativo)
                VALUES (?, 'VENDA', ?::numeric, ?, ?, ?, 'MANUAL', ?::timestamptz, now(),
                        ?::numeric, ?::numeric - ?::numeric, true)
                RETURNING id
                """, Long.class, diaId, valor, canal, forma, descricao, registradoEm, recebido, recebido,
                dinheiro ? valor : null);
    }

    /** Saída com o momento do registro informado. */
    protected Long saida(Long diaId, String registradoEm, String valor, String categoria, String origemRecurso,
                         String descricao) {
        return jdbc.queryForObject("""
                INSERT INTO lancamento (dia_id, tipo, valor, categoria, origem_recurso, descricao, origem,
                                        registrado_em, data_hora_criacao, ativo)
                VALUES (?, 'SAIDA', ?::numeric, ?, ?, ?, 'MANUAL', ?::timestamptz, now(), true)
                RETURNING id
                """, Long.class, diaId, valor, categoria, origemRecurso, descricao, registradoEm);
    }

    protected void estornadoEm(Long lancamentoId, String instante) {
        jdbc.update("UPDATE lancamento SET estornado_em = ?::timestamptz WHERE id = ?", instante, lancamentoId);
    }

    /**
     * O dia do cenário 7 do guia rápido, o do exemplo do contrato: 11/03/2026, com
     * troco de 50,00 na gaveta, contado de 231,00 e as cinco movimentações.
     */
    protected Long diaDoCenario7() {
        Long dia = diaEncerrado("2026-03-11", "08:00", "2026-03-11T22:10:00-03:00", "50.00", "236.00",
                "231.00", "-5.00");
        venda(dia, "2026-03-11T12:00:00-03:00", "64.00", "IFOOD", "PAGO_ONLINE_APP", "Pedido 1, Ana; sem cebola",
                null);
        Long estornada = venda(dia, "2026-03-11T14:10:00-03:00", "20.00", "WHATSAPP_BALCAO", "PIX", "=SOMA(A1)",
                null);
        estornadoEm(estornada, "2026-03-11T14:25:00-03:00");
        venda(dia, "2026-03-11T18:00:00-03:00", "256.00", "WHATSAPP_BALCAO", "DINHEIRO", "Venda do balcão",
                "300.00");
        saida(dia, "2026-03-11T21:30:00-03:00", "40.00", "PAGAMENTO_MOTOBOY", "GAVETA", "Troco para o motoboy");
        saida(dia, "2026-03-11T22:00:00-03:00", "30.00", "SANGRIA", "GAVETA", null);
        return dia;
    }

    /** O dia 10/03/2026 do exemplo da lista no contrato, exato. */
    protected Long diaDez() {
        Long dia = diaEncerrado("2026-03-10", "08:05", "2026-03-10T21:45:00-03:00", "0.00", "94.00", "94.00",
                "0.00");
        venda(dia, "2026-03-10T11:00:00-03:00", "150.00", "TELEFONE", "DINHEIRO", null, null);
        saida(dia, "2026-03-10T15:00:00-03:00", "56.00", "COMPRA_INSUMOS", "GAVETA", "Feira");
        return dia;
    }

    protected ResponseEntity<byte[]> exportarLista(String consulta) {
        return restTemplate.getForEntity(URI.create(url(EXPORTACAO_LISTA) + consulta), byte[].class);
    }

    protected ResponseEntity<Map> exportarListaComErro(String consulta) {
        return restTemplate.getForEntity(URI.create(url(EXPORTACAO_LISTA) + consulta), Map.class);
    }

    protected ResponseEntity<byte[]> exportarDetalhe(Object diaId) {
        return restTemplate.getForEntity(URI.create(url("/api/v1/dias/" + diaId + "/exportacao")), byte[].class);
    }

    protected ResponseEntity<Map> exportarDetalheComErro(String diaId) {
        return restTemplate.getForEntity(URI.create(url("/api/v1/dias/" + diaId + "/exportacao")), Map.class);
    }

    protected static String texto(ResponseEntity<byte[]> resposta) {
        return new String(resposta.getBody(), StandardCharsets.UTF_8);
    }

    /** Linhas do arquivo sem a marca de ordem de bytes e sem o vazio depois do último CRLF. */
    protected static List<String> linhas(ResponseEntity<byte[]> resposta) {
        String corpo = texto(resposta);
        List<String> partes = List.of(corpo.substring(BOM.length()).split(CRLF, -1));
        return partes.subList(0, partes.size() - 1);
    }

    /** Fotografia de dia e lançamento, para provar que nada foi gravado. */
    protected List<Map<String, Object>> fotografia() {
        return jdbc.queryForList("""
                SELECT 'dia' AS tabela, id, estado AS a, encerrado_em::text AS b, ativo::text AS c,
                       concat_ws('|', troco_inicial, valor_esperado, valor_contado, diferenca) AS d
                FROM dia
                UNION ALL
                SELECT 'lancamento', id, valor::text, tipo, ativo::text,
                       concat_ws('|', estornado_em, descricao, valor_recebido, troco)
                FROM lancamento
                ORDER BY 1, 2
                """);
    }
}
