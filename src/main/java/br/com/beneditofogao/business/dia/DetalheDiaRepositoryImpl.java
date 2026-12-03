package br.com.beneditofogao.business.dia;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Lê os valores do fechamento de um dia encerrado e os pedidos dele. Fica separado
 * do {@code DiaRepositoryImpl} para que o repositório do dia não passe a conhecer
 * os pedidos.
 */
@Repository
public class DetalheDiaRepositoryImpl implements IDetalheDiaRepository {

    private static final String SQL_FECHAMENTO = """
            SELECT troco_inicial, valor_esperado, valor_contado, diferenca
            FROM dia
            WHERE id = ?
            """;

    private final JdbcTemplate jdbc;

    public DetalheDiaRepositoryImpl(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public FechamentoValores buscarFechamento(Long diaId) {
        List<FechamentoValores> linhas = jdbc.query(SQL_FECHAMENTO, (rs, rowNum) -> new FechamentoValores(
                rs.getBigDecimal("troco_inicial"),
                rs.getBigDecimal("valor_esperado"),
                rs.getBigDecimal("valor_contado"),
                rs.getBigDecimal("diferenca")), diaId);
        return linhas.isEmpty() ? FechamentoValores.semConferencia() : linhas.get(0);
    }

    /**
     * As tabelas de pedido só chegam com a HU-015 e a HU-017; até lá nenhum pedido
     * existe e a lista vazia é verdadeira. A leitura real entra com a HU-018.
     */
    @Override
    public List<PedidoDetalheDTO> listarPedidos(Long diaId) {
        return List.of();
    }
}
