package br.com.beneditofogao.core.helpers;

import br.com.beneditofogao.core.domains.BaseModel;
import br.com.beneditofogao.core.dtos.BaseDTO;

public interface IGenericMapper<T extends BaseModel, D extends BaseDTO> {
    D toDto(T entity);
    T toEntity(D dto);
}
