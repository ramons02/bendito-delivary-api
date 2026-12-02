package br.com.beneditofogao.business.lancamento;

import java.util.Arrays;
import java.util.Optional;

public enum FormaPagamento {

    DINHEIRO("Dinheiro"),
    PIX("PIX"),
    CARTAO_CREDITO("Cartão de Crédito"),
    CARTAO_DEBITO("Cartão de Débito"),
    VOUCHER_VR("Voucher/VR"),
    PAGO_ONLINE_APP("Pago Online no App");

    private final String nome;

    FormaPagamento(String nome) {
        this.nome = nome;
    }

    public String getNome() {
        return nome;
    }

    public boolean isDinheiro() {
        return this == DINHEIRO;
    }

    public static Optional<FormaPagamento> de(String codigo) {
        return Arrays.stream(values())
                .filter(forma -> forma.name().equals(codigo))
                .findFirst();
    }
}
