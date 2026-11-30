package cl.duoc.incendios.gateway;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

final class TestTokens {

    static final String SECRET = "secreto-de-pruebas-con-mas-de-32-bytes!!";

    private TestTokens() {
    }

    static String token(String secret, String iss, Instant exp) {
        try {
            JWTClaimsSet claims = new JWTClaimsSet.Builder()
                    .issuer(iss).subject("1").claim("email", "a@b.cl").claim("rol", "ADMIN")
                    .issueTime(new Date()).expirationTime(Date.from(exp)).build();
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
            jwt.sign(new MACSigner(secret.getBytes(StandardCharsets.UTF_8)));
            return jwt.serialize();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static String valido() {
        return token(SECRET, "ms-usuarios", Instant.now().plusSeconds(3600));
    }
}
