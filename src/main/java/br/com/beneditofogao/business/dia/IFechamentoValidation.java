package br.com.beneditofogao.business.dia;

public interface IFechamentoValidation {

    /**
     * Valida e interpreta os valores na ordem do contrato: contado, troco e, só
     * quando {@code exigirEsperado}, o esperado. Lança a primeira recusa.
     */
    ValoresFechamento validar(FechamentoEntradaDTO entrada, boolean exigirEsperado);
}
