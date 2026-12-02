package com.devsuperior.hroauth.resources;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping(value = "/oauth")
public class TokenResource {

    private static final long ACCESS_TOKEN_VALIDITY_SECONDS = 86400L;

    @Value("${oauth.client.name:myappname123}")
    private String configuredClientName;

    @Value("${oauth.client.secret:myappsecret123}")
    private String configuredClientSecret;

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private JwtEncoder jwtEncoder;

    @PostMapping(value = "/token", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> issueToken(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestParam(value = "grant_type", required = false) String grantType,
            @RequestParam(value = "username", required = false) String username,
            @RequestParam(value = "password", required = false) String password,
            @RequestParam(value = "client_id", required = false) String formClientId,
            @RequestParam(value = "client_secret", required = false) String formClientSecret) {

        String[] clientCredentials = extractClientCredentials(authorizationHeader, formClientId, formClientSecret);
        if (clientCredentials == null
                || !configuredClientName.equals(clientCredentials[0])
                || !configuredClientSecret.equals(clientCredentials[1])) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(errorBody("invalid_client", "Invalid client credentials"));
        }

        if (!"password".equals(grantType)) {
            return ResponseEntity.badRequest()
                    .body(errorBody("unsupported_grant_type", "Unsupported grant type: " + grantType));
        }

        if (username == null || username.isBlank() || password == null) {
            return ResponseEntity.badRequest()
                    .body(errorBody("invalid_request", "Missing username or password"));
        }

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, password));
        } catch (AuthenticationException ex) {
            return ResponseEntity.badRequest()
                    .body(errorBody("invalid_grant", "Bad credentials"));
        }

        Instant now = Instant.now();
        String jti = UUID.randomUUID().toString();
        List<String> authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuedAt(now)
                .expiresAt(now.plusSeconds(ACCESS_TOKEN_VALIDITY_SECONDS))
                .subject(authentication.getName())
                .id(jti)
                .claim("user_name", authentication.getName())
                .claim("client_id", clientCredentials[0])
                .claim("scope", List.of("read", "write"))
                .claim("authorities", authorities)
                .build();

        JwsHeader jwsHeader = JwsHeader.with(MacAlgorithm.HS256).build();
        String tokenValue = jwtEncoder.encode(JwtEncoderParameters.from(jwsHeader, claims)).getTokenValue();

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("access_token", tokenValue);
        response.put("token_type", "bearer");
        response.put("expires_in", ACCESS_TOKEN_VALIDITY_SECONDS - 1);
        response.put("scope", "read write");
        response.put("jti", jti);
        return ResponseEntity.ok(response);
    }

    private String[] extractClientCredentials(String authorizationHeader, String formClientId, String formClientSecret) {
        if (authorizationHeader != null && authorizationHeader.startsWith("Basic ")) {
            try {
                String base64 = authorizationHeader.substring(6).trim();
                String decoded = new String(Base64.getDecoder().decode(base64), StandardCharsets.UTF_8);
                int separatorIndex = decoded.indexOf(':');
                if (separatorIndex > 0) {
                    return new String[]{
                            decoded.substring(0, separatorIndex),
                            decoded.substring(separatorIndex + 1)
                    };
                }
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
        if (formClientId != null && formClientSecret != null) {
            return new String[]{formClientId, formClientSecret};
        }
        return null;
    }

    private Map<String, Object> errorBody(String error, String description) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", error);
        body.put("error_description", description);
        return body;
    }
}
