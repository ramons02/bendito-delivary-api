package br.com.beneditofogao.core;

import br.com.beneditofogao.business.sessao.GeradorToken;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base de todo teste de integração e de regressão (*ControllerIT). Sobe um PostgreSQL real
 * em container, uma única vez por execução da suíte, e o Flyway aplica as migrations de
 * verdade. O container é iniciado no carregamento da classe e reaproveitado por todas as
 * classes de teste, para que o contexto do Spring também possa ser reaproveitado sem
 * apontar para uma porta que já foi fechada.
 *
 * <p>Desde a HU-013 toda rota de {@code /api/} exige a sessão do administrador. Antes de
 * cada teste a base cria uma sessão válida direto em {@code sessao_admin}, sem passar pela
 * entrada, e o {@link #restTemplate} envia o cookie dela em todo pedido. Os testes da
 * sessão usam {@link #restTemplateSemSessao()} ou {@link #comCookie(String)}. A credencial
 * de teste só existe neste código e no banco descartável do container.
 *
 * <p>Desde a HU-024 as contas ficam em {@code conta_admin} e a sessão só vale ligada a uma
 * conta ativa. A conta {@code admin}, com {@link #SENHA_TESTE}, é criada pela semeadura das
 * contas iniciais na primeira subida do contexto, com o banco vazio, a partir de
 * {@code ADMIN_USUARIO} e {@code ADMIN_SENHA_HASH}; as sessões de {@link #criarSessao} são dela.
 * O banco é compartilhado por toda a suíte: por isso nenhuma classe altera a conta
 * {@code admin}, e cada classe que cria contas usa usuários com prefixo próprio ({@code ccit-},
 * {@code mcit-}, {@code scit-}, {@code conc-}, {@code vadm-}) e cria no máximo oito contas, para
 * a suíte inteira ficar abaixo do limite de 50 contas (cinco classes, no máximo 40 contas mais
 * a {@code admin}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@TestPropertySource(properties = {"CORS_ORIGENS=http://localhost:5173", "ADMIN_USUARIO=admin"})
public abstract class AbstractIntegrationTest {

    /** Senha de teste do administrador, válida só no banco descartável dos testes. */
    protected static final String SENHA_TESTE = "senha-de-teste-da-api";
    protected static final String USUARIO_TESTE = "admin";
    protected static final String COOKIE_SESSAO = "bf_sessao";

    /** Codificador de custo baixo para as contas criadas pelos testes. */
    private static final BCryptPasswordEncoder CODIFICADOR_DE_TESTE = new BCryptPasswordEncoder(4);

    /** Resumo BCrypt da senha de teste, gerado a cada execução, com custo baixo para a suíte ser rápida. */
    protected static final String RESUMO_SENHA_TESTE = CODIFICADOR_DE_TESTE.encode(SENHA_TESTE);

    protected static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("DB_URL", POSTGRES::getJdbcUrl);
        registry.add("DB_USER", POSTGRES::getUsername);
        registry.add("DB_PASSWORD", POSTGRES::getPassword);
        registry.add("ADMIN_SENHA_HASH", () -> RESUMO_SENHA_TESTE);
    }

    @LocalServerPort
    protected int port;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    private RestTemplateBuilder construtorDeClientes;

    @Autowired
    private GeradorToken geradorToken;

    @Autowired
    private Clock relogioDoServidor;

    /** Cliente com o cookie da sessão de teste, criada antes de cada teste. */
    protected TestRestTemplate restTemplate;

    /** Código da sessão de teste, o valor do cookie enviado pelo {@link #restTemplate}. */
    protected String codigoSessao;

    @BeforeEach
    void abrirSessaoDeTeste() {
        OffsetDateTime agora = OffsetDateTime.now(relogioDoServidor);
        codigoSessao = criarSessao(agora, agora.plusHours(8));
        restTemplate = comCookie(codigoSessao);
    }

    @AfterEach
    void restaurarControleDeLogin() {
        jdbc.update("UPDATE controle_login SET falhas_seguidas = 0, bloqueado_ate = NULL WHERE id = 1");
    }

    protected String url(String path) {
        return "http://localhost:" + port + path;
    }

    /** Cliente sem cookie de sessão. */
    protected TestRestTemplate restTemplateSemSessao() {
        return new TestRestTemplate(construtorDeClientes);
    }

    /** Cliente que envia o cookie {@code bf_sessao} com o código informado em todo pedido. */
    protected TestRestTemplate comCookie(String codigo) {
        return new TestRestTemplate(construtorDeClientes.additionalInterceptors((pedido, corpo, execucao) -> {
            pedido.getHeaders().add(HttpHeaders.COOKIE, COOKIE_SESSAO + "=" + codigo);
            return execucao.execute(pedido, corpo);
        }));
    }

    /** Valor do cabeçalho {@code Cookie} da sessão de teste, para clientes HTTP montados no próprio teste. */
    protected String cabecalhoCookieSessao() {
        return COOKIE_SESSAO + "=" + codigoSessao;
    }

    /** Cria uma sessão da conta {@code admin} direto em {@code sessao_admin} e devolve o código dela. */
    protected String criarSessao(OffsetDateTime iniciadaEm, OffsetDateTime expiraEm) {
        return criarSessaoDaConta(idDaConta(USUARIO_TESTE), iniciadaEm, expiraEm);
    }

    /** Cria uma sessão válida por 8 horas da conta, direto em {@code sessao_admin}, e devolve o código. */
    protected String criarSessaoDaConta(Long contaId) {
        OffsetDateTime agora = agora();
        return criarSessaoDaConta(contaId, agora, agora.plusHours(8));
    }

    private String criarSessaoDaConta(Long contaId, OffsetDateTime iniciadaEm, OffsetDateTime expiraEm) {
        String codigo = geradorToken.novoCodigo();
        jdbc.update("""
                INSERT INTO sessao_admin (token_resumo, conta_id, usuario, iniciada_em, expira_em,
                                          data_hora_criacao, ativo)
                SELECT ?, id, usuario, ?, ?, now(), true FROM conta_admin WHERE id = ?
                """, geradorToken.resumo(codigo), iniciadaEm, expiraEm, contaId);
        return codigo;
    }

    /**
     * Cria a conta ativa direto em {@code conta_admin}, com o resumo BCrypt de custo 4, e devolve o
     * id. Se o usuário já existir (outro teste da mesma classe), a conta volta a ativa com a senha
     * informada, para cada classe usar sempre os mesmos usuários e não passar de oito contas.
     */
    protected Long criarConta(String usuario, String senha) {
        return jdbc.queryForObject("""
                INSERT INTO conta_admin (usuario, senha_resumo, data_hora_criacao, ativo)
                VALUES (?, ?, now(), true)
                ON CONFLICT (usuario) DO UPDATE SET senha_resumo = EXCLUDED.senha_resumo, ativo = true
                RETURNING id
                """, Long.class, usuario, CODIFICADOR_DE_TESTE.encode(senha));
    }

    /** Id da conta do usuário. */
    protected Long idDaConta(String usuario) {
        return jdbc.queryForObject("SELECT id FROM conta_admin WHERE usuario = ?", Long.class, usuario);
    }

    /** Resumo do código, como guardado em {@code sessao_admin.token_resumo}. */
    protected String resumoDe(String codigo) {
        return geradorToken.resumo(codigo);
    }

    protected OffsetDateTime agora() {
        return OffsetDateTime.now(relogioDoServidor);
    }
}
