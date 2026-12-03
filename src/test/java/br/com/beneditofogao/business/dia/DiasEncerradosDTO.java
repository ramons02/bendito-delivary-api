package br.com.beneditofogao.business.dia;

import java.util.List;

/**
 * Leitura da resposta do histórico só com os itens, nos campos da listagem mínima
 * da HU-002. Usada pelos testes que conferem que esses campos continuam iguais
 * depois da extensão da HU-009; os campos novos da resposta são ignorados.
 */
public record DiasEncerradosDTO(List<DiaDTO> itens) {
}
