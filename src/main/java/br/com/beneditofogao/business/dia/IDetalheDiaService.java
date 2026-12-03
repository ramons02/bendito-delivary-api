package br.com.beneditofogao.business.dia;

public interface IDetalheDiaService {

    /**
     * Devolve o detalhe de um dia encerrado. O identificador é texto de dígitos
     * ASCII; qualquer outro formato, ou dia inexistente, é dia não encontrado. O dia
     * em andamento é recusado com {@link DiaMensagens#DIA_NAO_ENCERRADO}.
     */
    DetalheDiaDTO obterDetalhe(String diaId);
}
