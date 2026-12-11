package br.com.beneditofogao.business.pedido;

import java.util.List;

/** Resposta de {@code GET /api/v1/dias/{diaId}/itens-vendidos}: o dia, os itens na ordem da relação e o total. */
public record ItensVendidosDTO(Long diaId, List<ItemVendidoDTO> itens, TotalItensVendidosDTO total) {
}
