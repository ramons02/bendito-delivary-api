package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class ItensVendidosMapperTest {

    private final ItensVendidosMapper mapper = new ItensVendidosMapper();

    @Test
    void montaARespostaNaOrdemRecebidaComDuasCasas() {
        RelacaoItensVendidos relacao = new RelacaoItensVendidos(List.of(
                new ItemVendido("Suco natural", 1, new BigDecimal("8")),
                new ItemVendido("Marmita grande", 3, new BigDecimal("84.0"))), 4, new BigDecimal("92"));

        ItensVendidosDTO dto = mapper.toDto(17L, relacao);

        assertEquals(17L, dto.diaId());
        assertEquals(List.of(new ItemVendidoDTO("Suco natural", 1, "8.00"),
                new ItemVendidoDTO("Marmita grande", 3, "84.00")), dto.itens());
        assertEquals(new TotalItensVendidosDTO(4, "92.00"), dto.total());
    }

    @Test
    void naoSomaNada() {
        RelacaoItensVendidos relacao = new RelacaoItensVendidos(List.of(
                new ItemVendido("Marmita grande", 3, new BigDecimal("84.00"))), 9, new BigDecimal("1.50"));

        assertEquals(new TotalItensVendidosDTO(9, "1.50"), mapper.toDto(17L, relacao).total());
    }

    @Test
    void relacaoVaziaComTotalZerado() {
        ItensVendidosDTO dto = mapper.toDto(18L, RelacaoItensVendidos.vazia());

        assertEquals(18L, dto.diaId());
        assertEquals(List.of(), dto.itens());
        assertEquals(new TotalItensVendidosDTO(0, "0.00"), dto.total());
    }
}
