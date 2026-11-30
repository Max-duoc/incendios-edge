package cl.duoc.incendios.gateway.filter;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/** Exige X-Origin-Verify (si ORIGIN_SECRET esta definido) y la quita antes de reenviar. */
@Component
public class OriginVerifyFilter implements WebFilter, Ordered {

    static final String HEADER = "X-Origin-Verify";

    private final byte[] secret;

    public OriginVerifyFilter(@Value("${ORIGIN_SECRET:}") String secret) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        if (secret.length == 0 || path.equals("/actuator/health")) {
            return chain.filter(exchange);
        }
        String recibido = exchange.getRequest().getHeaders().getFirst(HEADER);
        if (recibido == null
                || !MessageDigest.isEqual(secret, recibido.getBytes(StandardCharsets.UTF_8))) {
            return ErrorResponses.write(exchange, HttpStatus.FORBIDDEN, "Prohibido", "Origen no permitido");
        }
        ServerHttpRequest limpia = exchange.getRequest().mutate().headers(h -> h.remove(HEADER)).build();
        return chain.filter(exchange.mutate().request(limpia).build());
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
