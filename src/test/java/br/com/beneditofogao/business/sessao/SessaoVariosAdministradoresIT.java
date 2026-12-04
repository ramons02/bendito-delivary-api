package br.com.beneditofogao.business.sessao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import br.com.beneditofogao.core.AbstractIntegrationTest;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Vários administradores pela API real com PostgreSQL: a conta de {@code ADMIN_CONTAS_EXTRAS}
 * entra com a sua senha, a sessão guarda quem entrou e a confirmação devolve esse usuário.
 */
class SessaoVariosAdministradoresIT extends AbstractIntegrationTest {

    private static final String SESSAO = "/api/v1/sessao";
    private static final String SENHA_OUTRO = "outra-senha-de-teste";

    @DynamicPropertySource
    static void contaExtra(DynamicPropertyRegistry registry) {
        registry.add("ADMIN_CONTAS_EXTRAS", () -> "yure:" + new BCryptPasswordEncoder(4).encode(SENHA_OUTRO));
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

    @Test
    void cadaAdministradorEntraComASuaSenhaEAConfirmacaoDevolveQuemEntrou() {
        ResponseEntity<Map> outro = entrar("Yure", SENHA_OUTRO);
        ResponseEntity<Map> principal = entrar("admin", SENHA_TESTE);

        assertEquals(HttpStatus.OK, outro.getStatusCode());
        assertEquals(HttpStatus.OK, principal.getStatusCode());
        String codigoOutro = codigoDoCookie(outro);
        assertEquals("yure", jdbc.queryForObject("SELECT usuario FROM sessao_admin WHERE token_resumo = ?",
                String.class, resumoDe(codigoOutro)));
        assertEquals("yure", outro.getBody().get("usuario"));
        assertEquals("yure", comCookie(codigoOutro).getForObject(url(SESSAO), Map.class).get("usuario"));
        assertEquals("admin", comCookie(codigoDoCookie(principal)).getForObject(url(SESSAO), Map.class)
                .get("usuario"));
    }

    @Test
    void senhaDeUmAdministradorNaoAbreAContaDoOutro() {
        assertEquals(HttpStatus.UNAUTHORIZED, entrar("yure", SENHA_TESTE).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, entrar("admin", SENHA_OUTRO).getStatusCode());
    }
}
