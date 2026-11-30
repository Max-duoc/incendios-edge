package cl.duoc.incendios.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "JWT_SECRET=" + TestTokens.SECRET,
        "ORIGIN_SECRET=secreto-de-origen",
        "eureka.client.enabled=false"
})
class OriginFilterTests {

    @Autowired
    private WebTestClient client;

    @Test
    void sinCabeceraDeOrigenDevuelve403() {
        client.get().uri("/api/reportes").header("Authorization", "Bearer " + TestTokens.valido()).exchange()
                .expectStatus().isForbidden()
                .expectBody().jsonPath("$.status").isEqualTo(403);
    }

    @Test
    void cabeceraDeOrigenIncorrectaDevuelve403() {
        client.get().uri("/api/reportes").header("Authorization", "Bearer " + TestTokens.valido())
                .header("X-Origin-Verify", "incorrecto").exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void cabeceraCorrectaPermitePasar() {
        client.get().uri("/api/reportes").header("Authorization", "Bearer " + TestTokens.valido())
                .header("X-Origin-Verify", "secreto-de-origen").exchange()
                .expectStatus().value(s -> assertThat(s).isNotIn(401, 403));
    }

    @Test
    void healthEsLibreSinOrigen() {
        client.get().uri("/actuator/health").exchange().expectStatus().isOk();
    }
}
