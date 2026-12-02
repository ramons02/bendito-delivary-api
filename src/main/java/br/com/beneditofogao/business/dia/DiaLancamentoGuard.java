package br.com.beneditofogao.business.dia;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Guarda compartilhada pelas rotas de escrita de lançamento. Valida, na mesma
 * transação da gravação, que o dia informado é o dia em andamento.
 */
@Component
public class DiaLancamentoGuard {

    private final IDiaRepository repository;
    private final IDiaValidation validation;

    public DiaLancamentoGuard(IDiaRepository repository, IDiaValidation validation) {
        this.repository = repository;
        this.validation = validation;
    }

    @Transactional
    public DiaModel validar(String diaId) {
        Long id = validation.interpretarDiaId(diaId);
        DiaModel dia = repository.buscarPorId(id)
                .orElseThrow(() -> new DiaNaoEncontradoException());
        DiaModel emAndamento = repository.buscarEmAndamentoParaAtualizacao().orElse(null);
        validation.validarDiaAceitaEscrita(dia, emAndamento);
        return dia;
    }
}
