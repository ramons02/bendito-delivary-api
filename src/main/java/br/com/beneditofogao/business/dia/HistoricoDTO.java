package br.com.beneditofogao.business.dia;

import java.util.List;

/**
 * Resposta do histórico de dias encerrados (HU-009). {@code hoje} é a data do
 * restaurante em {@code AAAA-MM-DD}; {@code historicoVazio} diz se não existe
 * nenhum dia encerrado, com qualquer filtro. Tudo vem do mesmo instante.
 */
public record HistoricoDTO(
        String hoje,
        boolean historicoVazio,
        TotaisPeriodoDTO totais,
        List<HistoricoItemDTO> itens) {
}
