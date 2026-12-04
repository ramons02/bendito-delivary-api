package br.com.beneditofogao.business.marca;

import br.com.beneditofogao.business.marca.IMarcaValidation.MarcaValidada;
import br.com.beneditofogao.business.sessao.SessaoAtiva;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lê, grava e restaura a linha única da marca. A gravação e a restauração registram no log só o
 * número da conta da sessão (pesquisa, item 14), nunca a imagem nem os campos. Nada fora da
 * tabela {@code marca} é alterado: pedidos e lançamentos já gravados não mudam (cenário 15).
 */
@Service
public class MarcaService implements IMarcaService {

    private static final Logger log = LoggerFactory.getLogger(MarcaService.class);

    private final IMarcaRepository repository;
    private final IMarcaValidation validation;

    public MarcaService(IMarcaRepository repository, IMarcaValidation validation) {
        this.repository = repository;
        this.validation = validation;
    }

    @Override
    @Transactional(readOnly = true)
    public MarcaDTO ler() {
        return MarcaDTO.de(repository.ler());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<LogoMarca> lerLogo() {
        return repository.lerLogo();
    }

    @Override
    @Transactional
    public MarcaDTO salvar(SessaoAtiva sessao, MarcaRequest pedido) {
        MarcaValidada validada = validation.validar(pedido);
        repository.salvar(validada.marca(), validada.logo());
        log.info(MensagensMarca.LOG_MARCA_SALVA, sessao.contaId());
        return MarcaDTO.de(repository.ler());
    }

    @Override
    @Transactional
    public MarcaDTO restaurar(SessaoAtiva sessao) {
        repository.restaurar();
        log.info(MensagensMarca.LOG_MARCA_RESTAURADA, sessao.contaId());
        return MarcaDTO.de(repository.ler());
    }
}
