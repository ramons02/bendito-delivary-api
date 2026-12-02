package br.com.beneditofogao.business.dia;

import java.util.List;

/**
 * Listagem mínima dos dias encerrados, sem as movimentações.
 */
public record DiasEncerradosDTO(List<DiaDTO> itens) {
}
