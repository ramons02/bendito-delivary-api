package br.com.beneditofogao.core.repositories;

import br.com.beneditofogao.core.domains.BaseModel;

public interface IGenericRepository<T extends BaseModel> extends Repository<T> {}
