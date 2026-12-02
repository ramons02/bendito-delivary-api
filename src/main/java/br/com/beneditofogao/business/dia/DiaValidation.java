package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.exceptions.NegocioException;
import br.com.beneditofogao.core.validations.GenericValidation;
import org.springframework.stereotype.Component;

@Component
public class DiaValidation extends GenericValidation<DiaModel> implements IDiaValidation {

    @Override
    public void validar(DiaModel dia) throws NegocioException {
        naoNulo(dia.getDataInicio(), "Data de início");
        naoNulo(dia.getHoraInicio(), "Hora de início");
        naoNulo(dia.getEstado(), "Estado do dia");
    }
}
