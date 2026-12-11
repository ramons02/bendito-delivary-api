package br.com.beneditofogao.business.marca;

import br.com.beneditofogao.business.sessao.SessaoAtiva;
import java.util.Optional;

/** Identidade da marca (HU-024, História 4): leitura aberta, gravação e restauração com sessão. */
public interface IMarcaService {

    /** A identidade em uso. */
    MarcaDTO ler();

    /** A logo própria, ou vazio quando a marca usa a logo padrão. */
    Optional<LogoMarca> lerLogo();

    /** Confere, grava e devolve a identidade gravada; sem logo nova, mantém a atual. */
    MarcaDTO salvar(SessaoAtiva sessao, MarcaRequest pedido);

    /** Volta todos os campos ao padrão de uma vez e devolve o padrão. */
    MarcaDTO restaurar(SessaoAtiva sessao);
}
