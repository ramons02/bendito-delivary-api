package br.com.beneditofogao.business.marca;

import java.util.List;

/**
 * Os seis códigos da cor principal (FR-027). O servidor guarda e confere só o código, recebido
 * como texto; os tons ficam na tela.
 */
public final class CoresMarca {

    public static final String LARANJA = "LARANJA";
    public static final String TOMATE = "TOMATE";
    public static final String MOSTARDA = "MOSTARDA";
    public static final String ERVA = "ERVA";
    public static final String CEU = "CEU";
    public static final String GOIABA = "GOIABA";

    /** Os seis códigos, na ordem da lista da tela. */
    public static final List<String> CODIGOS = List.of(LARANJA, TOMATE, MOSTARDA, ERVA, CEU, GOIABA);

    private CoresMarca() {
    }

    /** Se o código, já normalizado, é um dos seis. */
    public static boolean valida(String codigo) {
        return codigo != null && CODIGOS.contains(codigo);
    }
}
