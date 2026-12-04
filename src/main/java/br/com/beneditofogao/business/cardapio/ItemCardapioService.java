package br.com.beneditofogao.business.cardapio;

import br.com.beneditofogao.business.dia.IdRotaFormato;
import br.com.beneditofogao.core.exceptions.FieldValidationException;
import br.com.beneditofogao.core.services.GenericService;
import java.util.List;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Regras do cardápio. Ordem do cadastro: normalizar, validar os campos, conferir o nome
 * repetido e gravar. Ordem da alteração: normalizar, validar os campos, conferir o
 * identificador e a existência, conferir o nome repetido sem o próprio item e gravar.
 * Inativar e reativar conferem o identificador e a existência e gravam a situação pedida,
 * sem depender da situação anterior. Cada ponto de entrada abre a própria transação.
 */
@Service("businessItemCardapioService")
public class ItemCardapioService extends GenericService<ItemCardapioModel, ItemCardapioDTO, IItemCardapioRepository>
        implements IItemCardapioService {

    static final String INDICE_NOME = "unique_item_cardapio_nome";

    private final ItemCardapioMapper mapper;
    private final IItemCardapioValidation validation;

    public ItemCardapioService(IItemCardapioRepository repository, ItemCardapioMapper mapper,
                               IItemCardapioValidation validation) {
        super(repository, "Item do cardápio");
        this.mapper = mapper;
        this.validation = validation;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ItemCardapioDTO> listar(String inativos) {
        if (inativos == null || "false".equals(inativos)) {
            return listarTodos(false);
        }
        if ("true".equals(inativos)) {
            return listarTodos(true);
        }
        throw new FieldValidationException(MensagensCardapio.CAMPO_INATIVOS, MensagensCardapio.INATIVOS_INVALIDO);
    }

    @Override
    @Transactional(readOnly = true)
    public ItemCardapioDTO buscar(String id) {
        return mapper.toDto(existente(id));
    }

    @Override
    @Transactional
    public ItemCardapioDTO criar(ItemCardapioEntrada entrada) {
        ItemCardapioEntrada normalizada = normalizar(entrada);
        validation.validar(normalizada);
        if (repository.existeNomeIgual(normalizada.nome(), null)) {
            throw nomeRepetido();
        }
        ItemCardapioModel item = mapper.paraModel(normalizada);
        try {
            return mapper.toDto(repository.salvar(item));
        } catch (DataIntegrityViolationException e) {
            throw traduzirDuplicidade(e);
        }
    }

    @Override
    @Transactional
    public ItemCardapioDTO atualizar(String id, ItemCardapioEntrada entrada) {
        ItemCardapioEntrada normalizada = normalizar(entrada);
        validation.validar(normalizada);
        ItemCardapioModel atual = existente(id);
        if (repository.existeNomeIgual(normalizada.nome(), atual.getId())) {
            throw nomeRepetido();
        }
        ItemCardapioModel item = mapper.paraModel(normalizada);
        item.setId(atual.getId());
        try {
            repository.atualizar(item);
        } catch (DataIntegrityViolationException e) {
            throw traduzirDuplicidade(e);
        }
        return mapper.toDto(repository.buscarPorId(atual.getId()).orElseThrow(ItemCardapioNaoEncontradoException::new));
    }

    @Override
    @Transactional
    public ItemCardapioDTO inativar(String id) {
        return definirAtivo(id, false);
    }

    @Override
    @Transactional
    public ItemCardapioDTO reativar(String id) {
        return definirAtivo(id, true);
    }

    private ItemCardapioDTO definirAtivo(String id, boolean ativo) {
        Long existente = existente(id).getId();
        repository.definirAtivo(existente, ativo);
        return mapper.toDto(repository.buscarPorId(existente).orElseThrow(ItemCardapioNaoEncontradoException::new));
    }

    /** Item existente pelo identificador do caminho, ou a recusa fixa de não encontrado. */
    protected ItemCardapioModel existente(String id) {
        return IdRotaFormato.interpretar(id)
                .flatMap(repository::buscarPorId)
                .orElseThrow(ItemCardapioNaoEncontradoException::new);
    }

    /** Pontas aparadas com {@code strip()} e texto vazio como ausente, antes da validação. */
    static ItemCardapioEntrada normalizar(ItemCardapioEntrada entrada) {
        if (entrada == null) {
            return new ItemCardapioEntrada(null, null);
        }
        return new ItemCardapioEntrada(aparar(entrada.nome()), aparar(entrada.preco()));
    }

    private static String aparar(String texto) {
        if (texto == null) {
            return null;
        }
        String aparado = texto.strip();
        return aparado.isEmpty() ? null : aparado;
    }

    static FieldValidationException nomeRepetido() {
        return new FieldValidationException(MensagensCardapio.CAMPO_NOME, MensagensCardapio.NOME_REPETIDO);
    }

    /**
     * A violação do índice único, na corrida entre duas gravações, vira a mesma recusa da
     * conferência prévia. Qualquer outra violação segue como erro interno.
     */
    static RuntimeException traduzirDuplicidade(DataIntegrityViolationException e) {
        Throwable causa = e.getMostSpecificCause();
        String texto = (String.valueOf(e.getMessage()) + " " + String.valueOf(causa.getMessage()))
                .toLowerCase(Locale.ROOT);
        if (texto.contains(INDICE_NOME)) {
            return nomeRepetido();
        }
        return e;
    }

    @Override
    protected ItemCardapioDTO toDTO(ItemCardapioModel entity) {
        return mapper.toDto(entity);
    }
}
