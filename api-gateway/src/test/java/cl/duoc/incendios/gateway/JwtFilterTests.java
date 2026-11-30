package cl.duoc.incendios.gateway;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "JWT_SECRET=" + TestTokens.SECRET,
        "ORIGIN_SECRET=",
        "eureka.client.enabled=false"
})
class JwtFilterTests {

    @Autowired
    private WebTestClient client;

    @Test
    void sinTokenDevuelve401Json() {
        client.get().uri("/api/reportes").exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.status").isEqualTo(401);
    }

    @Test
    void loginSinTokenEstaPermitido() {
        // pasa los filtros; sin servicios registrados el balanceador responde 503, nunca 401
        client.post().uri("/api/auth/login").exchange()
                .expectStatus().value(s -> org.assertj.core.api.Assertions.assertThat(s).isNotEqualTo(401));
    }

    @Test
    void getEnAuthSinTokenExige401() {
        client.get().uri("/api/auth/login").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void tokenVencidoDevuelve401() {
        String t = TestTokens.token(TestTokens.SECRET, "ms-usuarios", Instant.now().minusSeconds(3600));
        client.get().uri("/api/reportes").header("Authorization", "Bearer " + t).exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void firmaInvalidaDevuelve401() {
        String t = TestTokens.token("otro-secreto-distinto-de-32-bytes-o-mas!!", "ms-usuarios",
                Instant.now().plusSeconds(3600));
        client.get().uri("/api/reportes").header("Authorization", "Bearer " + t).exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void issuerIncorrectoDevuelve401() {
        String t = TestTokens.token(TestTokens.SECRET, "otro", Instant.now().plusSeconds(3600));
        client.get().uri("/api/reportes").header("Authorization", "Bearer " + t).exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void tokenValidoPasaElFiltro() {
        client.get().uri("/api/reportes").header("Authorization", "Bearer " + TestTokens.valido()).exchange()
                .expectStatus().value(s -> org.assertj.core.api.Assertions.assertThat(s).isNotIn(401, 403));
    }

    @Test
    void healthEsLibre() {
        client.get().uri("/actuator/health").exchange().expectStatus().isEqualTo(HttpStatus.OK);
    }
}
