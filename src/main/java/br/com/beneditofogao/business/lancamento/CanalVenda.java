package br.com.beneditofogao.business.lancamento;

import java.util.Arrays;
import java.util.Optional;

public enum CanalVenda {

    WHATSAPP_BALCAO("WhatsApp/Balcão"),
    TELEFONE("Telefone"),
    IFOOD("iFood"),
    APP_PROPRIO("App Próprio"),
    RAPPI_OUTROS("Rappi/Outros");

    private final String nome;

    CanalVenda(String nome) {
        this.nome = nome;
    }

    public String getNome() {
        return nome;
    }

    public static Optional<CanalVenda> de(String codigo) {
        return Arrays.stream(values())
                .filter(canal -> canal.name().equals(codigo))
                .findFirst();
    }
}
