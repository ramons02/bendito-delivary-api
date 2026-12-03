package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.business.lancamento.LancamentoDTO;
import java.util.List;

/**
 * Consulta detalhada de um dia encerrado (HU-010). Todas as partes vêm da mesma
 * leitura: o dia, o resumo da HU-006, os valores do fechamento da HU-008, as
 * movimentações da listagem da HU-007, a relação de itens vendidos e os pedidos.
 * Os valores são texto decimal com duas casas.
 */
public record DetalheDiaDTO(
        Long diaId,
        String estado,
        String dataInicio,
        String horaInicio,
        String encerradoEm,
        ResumoDiaDTO resumo,
        FechamentoDetalheDTO fechamento,
        List<LancamentoDTO> movimentacoes,
        List<ItemVendidoDetalheDTO> itensVendidos,
        ItensVendidosTotalDTO itensVendidosTotal,
        List<PedidoDetalheDTO> pedidos) {
}
