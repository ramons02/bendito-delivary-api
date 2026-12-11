package br.com.beneditofogao.business.sessao;

import br.com.beneditofogao.business.sessao.IControleLoginRepository.ControleLogin;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.OptionalLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Regra das tentativas erradas seguidas da spec 013, usada pela entrada e por Minha conta
 * (HU-024, FR-012 e FR-013), na mesma contagem global de {@code controle_login}. Todos os
 * métodos recebem o estado já lido por {@link IControleLoginRepository#travar()}, na mesma
 * transação, para que tentativas simultâneas contem uma vez cada uma.
 */
@Component
public class ControleTentativas {

    /**
     * O log das tentativas continua o da sessão (spec 013): a recusa e o início do bloqueio ficam
     * junto da entrada e da saída, venham do login ou de Minha conta.
     */
    private static final Logger log = LoggerFactory.getLogger(SessaoService.class);

    private final IControleLoginRepository controleLogin;
    private final SessaoPropriedades propriedades;

    public ControleTentativas(IControleLoginRepository controleLogin, SessaoPropriedades propriedades) {
        this.controleLogin = controleLogin;
        this.propriedades = propriedades;
    }

    /**
     * Os segundos que faltam para o fim do bloqueio, arredondados para cima e no mínimo 1, ou
     * vazio sem bloqueio em curso. Não grava nada: o bloqueio não é estendido.
     */
    public OptionalLong bloqueioRestante(ControleLogin controle, OffsetDateTime agora) {
        OffsetDateTime bloqueadoAte = controle.bloqueadoAte();
        if (bloqueadoAte == null || !bloqueadoAte.isAfter(agora)) {
            return OptionalLong.empty();
        }
        Duration falta = Duration.between(agora, bloqueadoAte);
        long segundos = falta.getSeconds() + (falta.getNano() > 0 ? 1 : 0);
        return OptionalLong.of(Math.max(segundos, 1));
    }

    /**
     * Conta uma tentativa errada. Abaixo do limite, grava a contagem somada; no limite, zera a
     * contagem, inicia o bloqueio e devolve os segundos dele.
     */
    public OptionalLong registrarFalha(ControleLogin controle, OffsetDateTime agora) {
        log.warn(MensagensSessao.LOG_TENTATIVA_RECUSADA);
        int falhas = controle.falhasSeguidas() + 1;
        if (falhas < propriedades.maxTentativas()) {
            controleLogin.atualizar(falhas, controle.bloqueadoAte());
            return OptionalLong.empty();
        }
        int segundos = propriedades.bloqueioSegundos();
        controleLogin.atualizar(0, agora.plusSeconds(segundos));
        log.warn(MensagensSessao.LOG_BLOQUEIO, segundos);
        return OptionalLong.of(segundos);
    }

    /** Senha conferida certa: zera a contagem, sem mexer no fim de um bloqueio já passado. */
    public void zerar(ControleLogin controle) {
        controleLogin.atualizar(0, controle.bloqueadoAte());
    }
}
