package cl.duoc.incendios.gateway.filter;

import org.springframework.core.Ordered;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/** Exige JWT valido salvo POST /api/auth/** y /actuator/health. */
@Component
public class JwtAuthFilter implements WebFilter, Ordered {

    private final ReactiveJwtDecoder decoder;

    public JwtAuthFilter(ReactiveJwtDecoder decoder) {
        this.decoder = decoder;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        boolean publica = path.equals("/actuator/health")
                || (HttpMethod.POST.equals(exchange.getRequest().getMethod()) && path.startsWith("/api/auth/"));
        if (publica) {
            return chain.filter(exchange);
        }
        String auth = exchange.getRequest().getHeaders().getFirst("Authorization");
        if (auth == null || auth.length() < 8 || !auth.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return noAutorizado(exchange);
        }
        return decoder.decode(auth.substring(7).trim())
                .flatMap(jwt -> chain.filter(exchange))
                .onErrorResume(e -> e instanceof org.springframework.security.oauth2.jwt.JwtException
                        ? noAutorizado(exchange) : Mono.error(e));
    }

    private Mono<Void> noAutorizado(ServerWebExchange exchange) {
        return ErrorResponses.write(exchange, HttpStatus.UNAUTHORIZED, "No autorizado", "Token ausente o invalido");
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }
}
