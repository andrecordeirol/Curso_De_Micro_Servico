package com.devsuperior.hrapigatewayzuul;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HrApiGatewayZuulApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void contextLoads() {
    }

    @Test
    void protectedEndpointShouldRequireAuthentication() throws Exception {
        mockMvc.perform(get("/hr-worker/workers"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void operatorRoleShouldBeForbiddenFromAdminActuatorEndpoint() throws Exception {
        String token = createToken(List.of("ROLE_OPERATOR"));

        mockMvc.perform(get("/actuator/health")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminRoleShouldAccessAdminActuatorEndpoint() throws Exception {
        String token = createToken(List.of("ROLE_ADMIN"));

        mockMvc.perform(get("/actuator/health")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
    }

    private String createToken(List<String> authorities) throws Exception {
        byte[] keyBytes = MessageDigest.getInstance("SHA-256")
                .digest("MY-JWT-SECRET".getBytes(StandardCharsets.UTF_8));
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(
                new ImmutableSecret<>(new SecretKeySpec(keyBytes, "HmacSHA256")));

        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .subject("test@gmail.com")
                .claim("authorities", authorities)
                .build();

        return encoder.encode(JwtEncoderParametersFactory.params(claims)).getTokenValue();
    }

    private static final class JwtEncoderParametersFactory {
        private static org.springframework.security.oauth2.jwt.JwtEncoderParameters params(JwtClaimsSet claims) {
            return org.springframework.security.oauth2.jwt.JwtEncoderParameters.from(
                    JwsHeader.with(MacAlgorithm.HS256).build(), claims);
        }
    }
}
