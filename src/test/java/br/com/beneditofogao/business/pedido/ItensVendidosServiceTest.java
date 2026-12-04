package br.com.beneditofogao.business.pedido;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.beneditofogao.business.dia.DiaMensagens;
import br.com.beneditofogao.business.dia.DiaModel;
import br.com.beneditofogao.business.dia.EstadoDia;
import br.com.beneditofogao.business.dia.IDiaRepository;
import br.com.beneditofogao.core.exceptions.EntidadeNaoEncontradaException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@ExtendWith(MockitoExtension.class)
class ItensVendidosServiceTest {

    @Mock IItensVendidosRepository repository;
    @Mock IDiaRepository diaRepository;

    ItensVendidosService service;

    @BeforeEach
    void preparar() {
        service = new ItensVendidosService(repository, diaRepository, new ItensVendidosMapper());
    }

    private static ItemVendido item(String nome, int quantidade, String valor) {
        return new ItemVendido(nome, quantidade, new BigDecimal(valor));
    }

    private static List<String> nomes(RelacaoItensVendidos relacao) {
        return relacao.itens().stream().map(ItemVendido::nome).toList();
    }

    private static DiaModel dia(Long id, EstadoDia estado) {
        DiaModel dia = new DiaModel();
        dia.setId(id);
        dia.setEstado(estado);
        return dia;
    }

    @Test
    void ordenaPelaQuantidadeDaMaiorParaAMenor() {
        when(repository.listarPorDia(17L)).thenReturn(List.of(item("Suco natural", 1, "8.00"),
                item("Marmita grande", 3, "84.00"), item("Marmita pequena", 2, "40.00")));

        RelacaoItensVendidos relacao = service.listarPorDia(17L);

        assertEquals(List.of("Marmita grande", "Marmita pequena", "Suco natural"), nomes(relacao));
    }

    @Test
    void empatePeloNomeSemDiferenciarMaiusculasNemAcentos() {
        when(repository.listarPorDia(17L)).thenReturn(List.of(item("Suco natural", 1, "8.00"),
                item("Acerola", 1, "7.00"), item("Água", 1, "4.00"), item("açaí", 1, "12.00"),
                item("Marmita pequena", 2, "40.00")));

        RelacaoItensVendidos relacao = service.listarPorDia(17L);

        assertEquals(List.of("Marmita pequena", "açaí", "Acerola", "Água", "Suco natural"), nomes(relacao));
    }

    @Test
    void empatePersistenteResolvidoPeloCodigoDoTexto() {
        when(repository.listarPorDia(17L)).thenReturn(List.of(item("suco", 1, "8.00"), item("Suco", 1, "8.00"),
                item("Súco", 1, "8.00")));

        RelacaoItensVendidos relacao = service.listarPorDia(17L);

        assertEquals(List.of("Suco", "Súco", "suco"), nomes(relacao));
    }

    @Test
    void totalSomadoComDecimaisExatos() {
        when(repository.listarPorDia(17L)).thenReturn(List.of(item("Bala", 1, "0.10"), item("Chiclete", 1, "0.10"),
                item("Pirulito", 1, "0.10")));

        RelacaoItensVendidos relacao = service.listarPorDia(17L);

        assertEquals(3, relacao.quantidadeTotal());
        assertEquals(0, new BigDecimal("0.30").compareTo(relacao.valorTotal()));
        assertEquals("0.30", relacao.valorTotal().toPlainString());
    }

    @Test
    void totalDoExemploDoModeloDeDados() {
        when(repository.listarPorDia(17L)).thenReturn(List.of(item("Suco natural", 1, "8.00"),
                item("Marmita grande", 3, "84.00")));

        RelacaoItensVendidos relacao = service.listarPorDia(17L);

        assertEquals(4, relacao.quantidadeTotal());
        assertEquals(new BigDecimal("92.00"), relacao.valorTotal());
    }

    @Test
    void relacaoVaziaComTotalZerado() {
        when(repository.listarPorDia(17L)).thenReturn(List.of());

        RelacaoItensVendidos relacao = service.listarPorDia(17L);

        assertTrue(relacao.itens().isEmpty());
        assertEquals(0, relacao.quantidadeTotal());
        assertEquals("0.00", ItensVendidosMapper.valor(relacao.valorTotal()));
    }

    @Test
    void listarPorDiaNaoConfereODia() {
        when(repository.listarPorDia(17L)).thenReturn(List.of());

        service.listarPorDia(17L);

        verifyNoInteractions(diaRepository);
    }

    @Test
    void obterDoDiaDevolveARelacaoDoDiaFormatada() {
        when(diaRepository.buscarPorId(17L)).thenReturn(Optional.of(dia(17L, EstadoDia.EM_ANDAMENTO)));
        when(repository.listarPorDia(17L)).thenReturn(List.of(item("Suco natural", 1, "8"),
                item("Marmita grande", 3, "84")));

        ItensVendidosDTO dto = service.obterDoDia("17");

        assertEquals(17L, dto.diaId());
        assertEquals(List.of(new ItemVendidoDTO("Marmita grande", 3, "84.00"),
                new ItemVendidoDTO("Suco natural", 1, "8.00")), dto.itens());
        assertEquals(new TotalItensVendidosDTO(4, "92.00"), dto.total());
    }

    @Test
    void obterDoDiaValeParaODiaEncerrado() {
        when(diaRepository.buscarPorId(17L)).thenReturn(Optional.of(dia(17L, EstadoDia.ENCERRADO)));
        when(repository.listarPorDia(17L)).thenReturn(List.of());

        ItensVendidosDTO dto = service.obterDoDia("17");

        assertEquals(new TotalItensVendidosDTO(0, "0.00"), dto.total());
    }

    @Test
    void zerosAEsquerdaLeemODia17() {
        when(diaRepository.buscarPorId(17L)).thenReturn(Optional.of(dia(17L, EstadoDia.EM_ANDAMENTO)));
        when(repository.listarPorDia(17L)).thenReturn(List.of());

        assertEquals(17L, service.obterDoDia("017").diaId());
        verify(repository).listarPorDia(17L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "atual", "+17", "-1", " 17", "17 ", "", "١٧", "１７",
            "99999999999999999999", "9223372036854775808"})
    void formatoInvalidoRecusadoSemLerNada(String diaId) {
        EntidadeNaoEncontradaException erro = assertThrows(EntidadeNaoEncontradaException.class,
                () -> service.obterDoDia(diaId));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, erro.getMessage());
        verifyNoInteractions(diaRepository, repository);
    }

    @Test
    void diaNuloRecusado() {
        assertThrows(EntidadeNaoEncontradaException.class, () -> service.obterDoDia(null));
        verifyNoInteractions(diaRepository, repository);
    }

    @Test
    void diaInexistenteRecusadoSemLerARelacao() {
        when(diaRepository.buscarPorId(99L)).thenReturn(Optional.empty());

        EntidadeNaoEncontradaException erro = assertThrows(EntidadeNaoEncontradaException.class,
                () -> service.obterDoDia("99"));

        assertEquals(DiaMensagens.DIA_NAO_ENCONTRADO, erro.getMessage());
        verifyNoInteractions(repository);
    }

    @Test
    void osDoisMetodosAbremTransacaoSomenteLeituraRepeatableRead() throws Exception {
        for (Method metodo : List.of(ItensVendidosService.class.getMethod("listarPorDia", Long.class),
                ItensVendidosService.class.getMethod("obterDoDia", String.class))) {
            Transactional transacao = metodo.getAnnotation(Transactional.class);
            assertTrue(transacao.readOnly(), metodo.getName());
            assertEquals(Isolation.REPEATABLE_READ, transacao.isolation(), metodo.getName());
            assertEquals(Propagation.REQUIRED, transacao.propagation(), metodo.getName());
        }
    }
}
