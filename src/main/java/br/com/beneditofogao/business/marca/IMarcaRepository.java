package br.com.beneditofogao.business.marca;

import java.util.Optional;

/** Acesso à linha única de {@code marca} (id 1), inserida pela migração V16 e nunca apagada. */
public interface IMarcaRepository {

    /** A identidade gravada, sem a imagem; {@code logoVersao} nulo sem logo própria. */
    MarcaModel ler();

    /** A imagem e o tipo da logo própria, ou vazio quando a marca usa a logo padrão. */
    Optional<LogoMarca> lerLogo();

    /**
     * Grava os campos. Com {@code logo}, grava também a imagem e o tipo e soma 1 a
     * {@code logo_versao}; com {@code logo} nulo, mantém a imagem atual.
     */
    void salvar(MarcaModel marca, LogoMarca logo);

    /**
     * Volta os campos aos valores de {@link MarcaPadrao}, com imagem e tipo nulos. A
     * {@code logo_versao} não volta a zero, para a próxima logo própria nunca repetir um endereço
     * já guardado pelo navegador.
     */
    void restaurar();
}
