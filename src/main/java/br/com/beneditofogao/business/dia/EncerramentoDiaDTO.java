package br.com.beneditofogao.business.dia;

/**
 * Resposta do encerramento: o dia que foi fechado e o novo dia em andamento.
 */
public record EncerramentoDiaDTO(DiaDTO diaEncerrado, DiaDTO diaEmAndamento) {
}
