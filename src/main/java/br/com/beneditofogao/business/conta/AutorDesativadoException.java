package br.com.beneditofogao.business.conta;

/**
 * A conta da sessão que pede a ação foi desativada antes de a ação ser feita (FR-022). Os
 * controladores do módulo respondem {@code 401} {@code Faça o login para continuar.}, sem
 * tratador no {@code core/}.
 */
public class AutorDesativadoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AutorDesativadoException() {
        super("A conta da sessão está desativada.");
    }
}
