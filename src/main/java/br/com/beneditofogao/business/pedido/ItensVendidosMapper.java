package br.com.beneditofogao.business.pedido;

import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * Monta a resposta da rota a partir da relação, sem reordenar nem somar. Os valores saem
 * com duas casas e {@code toPlainString}.
 */
@Component
public class ItensVendidosMapper {

    public ItensVendidosDTO toDto(Long diaId, RelacaoItensVendidos relacao) {
        return new ItensVendidosDTO(
                diaId,
                relacao.itens().stream()
                        .map(item -> new ItemVendidoDTO(item.nome(), item.quantidade(), valor(item.valor())))
                        .toList(),
                new TotalItensVendidosDTO(relacao.quantidadeTotal(), valor(relacao.valorTotal())));
    }

    static String valor(BigDecimal valor) {
        return valor.setScale(2).toPlainString();
    }
}
