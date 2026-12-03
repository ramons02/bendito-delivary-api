package br.com.beneditofogao.business.dia;

import java.util.List;

/**
 * Leituras próprias da consulta detalhada de um dia encerrado (HU-010). Nenhum
 * método grava.
 */
public interface IDetalheDiaRepository {

    /**
     * Os valores do fechamento gravados no dia pela HU-008, todos nulos quando o dia
     * não teve conferência ou não existe.
     */
    FechamentoValores buscarFechamento(Long diaId);

    /** Pedidos do dia, do mais recente para o mais antigo. */
    List<PedidoDetalheDTO> listarPedidos(Long diaId);
}
