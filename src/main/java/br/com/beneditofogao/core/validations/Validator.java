package br.com.beneditofogao.core.validations;

import br.com.beneditofogao.core.exceptions.NegocioException;

public interface Validator<T> {
    void validar(T entity) throws NegocioException;
}
