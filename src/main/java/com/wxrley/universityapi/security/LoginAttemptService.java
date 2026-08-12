package com.wxrley.universityapi.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Throttle de login contra brute-force: aplica um soft-lock temporário a um username
 * após uma sequência de falhas. A chave é o username (não o IP) — protege uma conta-alvo
 * mesmo quando o ataque vem de vários IPs, o que o rate limit por IP da borda (k8s ingress)
 * não cobre; as duas camadas se complementam.
 *
 * O estado vive num cache Caffeine com expireAfterWrite: passado BLOCK_DURATION sem novas
 * falhas, a contagem expira sozinha — soft-lock que se solta, não lockout duro (que viraria
 * um vetor de DoS, bloqueando usuários legítimos de propósito).
 *
 * Estado em memória, por instância: cada pod conta as falhas de login isoladamente, então o teto de
 * MAX_ATTEMPTS falhas por username vale por pod. Com o deploy atual de replicas=1
 * (k8s/app-deployment.yaml), esse teto por pod equivale ao teto global da conta.
 */
@Component
public class LoginAttemptService {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptService.class);

    // Política do soft-lock: bloqueia após MAX_ATTEMPTS falhas e libera BLOCK_DURATION
    // depois da última falha registrada.
    private static final int MAX_ATTEMPTS = 5;
    private static final Duration BLOCK_DURATION = Duration.ofMinutes(15);
    // Teto de entradas: impede que muitos usernames distintos inflem o cache sem limite (cada falha cria
    // uma entrada por BLOCK_DURATION). Caffeine (Window-TinyLFU) despeja as menos úteis sob pressão.
    private static final long MAX_TRACKED_USERNAMES = 100_000;

    private final Cache<String, Integer> attemptsByUsername = Caffeine.newBuilder()
            .maximumSize(MAX_TRACKED_USERNAMES)
            .expireAfterWrite(BLOCK_DURATION)
            .build();

    /**
     * Registra uma falha de login do username, incrementando a contagem de forma atômica
     * (merge sobre a view ConcurrentMap do cache). O write reinicia a janela do
     * expireAfterWrite, então um ataque sustentado mantém a conta em soft-lock. A falha que atinge o
     * limite e bloqueia a conta é registrada em log.
     *
     * @param username conta-alvo da tentativa malsucedida
     */
    public void loginFailed(String username) {
        int attempts = attemptsByUsername.asMap().merge(username, 1, Integer::sum);
        // Auditoria de segurança (OWASP A09): o bloqueio da conta é o indício mais forte de força bruta em
        // curso e, sem esta linha, seria o único evento de segurança da API sem rastro — as recusas 401 e
        // 403 já são registradas. Só na transição, para não repetir a linha a cada tentativa já bloqueada.
        if (attempts == MAX_ATTEMPTS) {
            log.warn("Account '{}' soft-locked after {} failed login attempts", username, attempts);
        }
    }

    /**
     * Zera a contagem do username, liberando-o imediatamente. Chamado após autenticação
     * bem-sucedida para não penalizar quem errou a senha e em seguida acertou.
     *
     * @param username conta que autenticou com sucesso
     */
    public void loginSucceeded(String username) {
        attemptsByUsername.invalidate(username);
    }

    /**
     * Indica se o username está em soft-lock — atingiu MAX_ATTEMPTS falhas dentro da janela.
     * Consultado antes de autenticar; quem chama recusa a tentativa (429).
     *
     * @param username conta a verificar
     * @return true se novas tentativas devem ser bloqueadas no momento
     */
    public boolean isBlocked(String username) {
        Integer attempts = attemptsByUsername.getIfPresent(username);
        return attempts != null && attempts >= MAX_ATTEMPTS;
    }

    /**
     * Retorna os segundos restantes até o soft-lock do username expirar — o valor do header
     * Retry-After do 429. Derivado da idade da entrada no cache (expireAfterWrite) contra
     * BLOCK_DURATION; retorna 0 se a entrada não existir mais (janela expirou entre a checagem
     * de isBlocked e esta consulta).
     *
     * @param username conta em soft-lock
     * @return segundos restantes do bloqueio, ou 0 se desconhecido
     */
    public long blockedForSeconds(String username) {
        return attemptsByUsername.policy().expireAfterWrite()
                .flatMap(expiration -> expiration.ageOf(username))
                .map(age -> BLOCK_DURATION.minus(age).toSeconds())
                .filter(remaining -> remaining > 0)
                .orElse(0L);
    }
}
