package br.com.beneditofogao.business.sessao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Vários administradores pela API real com PostgreSQL: a segunda conta, criada direto no banco
 * (HU-024), entra com a sua senha, a sessão fica ligada à conta e a confirmação devolve quem
 * entrou.
 */
class SessaoVariosAdministradoresIT extends AbstractIntegrationTest {

    private static final String SESSAO = "/api/v1/sessao";
    private static final String OUTRO = "vadm-yure";
    private static final String SENHA_OUTRO = "outra-senha-de-teste";

    private Long contaOutro;

    @BeforeEach
    void criarOutraConta() {
        contaOutro = criarConta(OUTRO, SENHA_OUTRO);
    }

    private ResponseEntity<Map> entrar(String usuario, String senha) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return restTemplateSemSessao().postForEntity(url(SESSAO),
                new HttpEntity<>(Map.of("usuario", usuario, "senha", senha), cabecalhos), Map.class);
    }

    private static String codigoDoCookie(ResponseEntity<?> resposta) {
        String cookie = resposta.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertNotNull(cookie);
        return cookie.substring("bf_sessao=".length(), cookie.indexOf(';'));
    }

    private Long contaDaSessao(String codigo) {
        return jdbc.queryForObject("SELECT conta_id FROM sessao_admin WHERE token_resumo = ?", Long.class,
                resumoDe(codigo));
    }

    @Test
    void cadaAdministradorEntraComASuaSenhaEAConfirmacaoDevolveQuemEntrou() {
        ResponseEntity<Map> outro = entrar("VADM-Yure", SENHA_OUTRO);
        ResponseEntity<Map> principal = entrar("admin", SENHA_TESTE);

        assertEquals(HttpStatus.OK, outro.getStatusCode());
        assertEquals(HttpStatus.OK, principal.getStatusCode());
        String codigoOutro = codigoDoCookie(outro);
        String codigoPrincipal = codigoDoCookie(principal);
        assertEquals(OUTRO, jdbc.queryForObject("SELECT usuario FROM sessao_admin WHERE token_resumo = ?",
                String.class, resumoDe(codigoOutro)));
        assertEquals(contaOutro, contaDaSessao(codigoOutro));
        assertEquals(idDaConta("admin"), contaDaSessao(codigoPrincipal));
        assertEquals(OUTRO, outro.getBody().get("usuario"));
        assertEquals(OUTRO, comCookie(codigoOutro).getForObject(url(SESSAO), Map.class).get("usuario"));
        assertEquals("admin", comCookie(codigoPrincipal).getForObject(url(SESSAO), Map.class).get("usuario"));
    }

    @Test
    void senhaDeUmAdministradorNaoAbreAContaDoOutro() {
        assertEquals(HttpStatus.UNAUTHORIZED, entrar(OUTRO, SENHA_TESTE).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, entrar("admin", SENHA_OUTRO).getStatusCode());
    }
}
