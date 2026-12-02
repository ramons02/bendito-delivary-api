package br.com.beneditofogao.business.dia;

import br.com.beneditofogao.core.exceptions.BusinessException;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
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

    @Override
    public Long interpretarDiaId(String diaId) {
        if (diaId == null || diaId.isBlank()) {
            throw new FieldValidationException("diaId", DiaMensagens.DIA_ID_OBRIGATORIO);
        }
        try {
            return Long.valueOf(diaId.trim());
        } catch (NumberFormatException e) {
            throw new DiaNaoEncontradoException();
        }
    }

    @Override
    public void validarEncerramento(DiaModel dia, DiaModel emAndamento) {
        if (dia.getEstado() != EstadoDia.EM_ANDAMENTO
                || emAndamento == null
                || !dia.getId().equals(emAndamento.getId())) {
            throw new BusinessException(DiaMensagens.DIA_JA_ENCERRADO);
        }
    }

    @Override
    public void validarTemMovimentacoes(boolean existe) {
        if (!existe) {
            throw new BusinessException(DiaMensagens.DIA_SEM_MOVIMENTACOES);
        }
    }

    @Override
    public void validarDiaAceitaEscrita(DiaModel dia, DiaModel emAndamento) {
        if (dia.getEstado() != EstadoDia.EM_ANDAMENTO
                || emAndamento == null
                || !dia.getId().equals(emAndamento.getId())) {
            throw new BusinessException(DiaMensagens.DIA_ENCERRADO);
        }
    }
}
