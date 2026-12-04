package br.com.beneditofogao.business.sessao;

public interface ISessaoValidation {

    /**
     * Confere os campos da entrada: primeiro o usuário aparado, depois a senha, sem
     * aparar. Campo vazio ou ausente lança a recusa fixa com o nome do campo.
     */
    void validar(EntradaRequest entrada);
}
