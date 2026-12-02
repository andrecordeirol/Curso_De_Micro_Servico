package com.devsuperior.hroauth;

import com.devsuperior.hroauth.entities.Role;
import com.devsuperior.hroauth.entities.User;
import com.devsuperior.hroauth.feignclients.UserFeingClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HrOauthApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    @MockitoBean
    private UserFeingClient userFeingClient;

    @Test
    void contextLoads() {
    }

    @Test
    void tokenEndpointShouldIssueJwtForValidPasswordGrant() throws Exception {
        User user = new User(1L, "Leia Red", "leia@gmail.com", passwordEncoder.encode("123456"));
        user.getRoles().add(new Role(1L, "ROLE_OPERATOR"));
        user.getRoles().add(new Role(2L, "ROLE_ADMIN"));

        when(userFeingClient.findByEmail("leia@gmail.com")).thenReturn(ResponseEntity.ok(user));

        String basicAuth = "Basic " + Base64.getEncoder()
                .encodeToString("myappname123:myappsecret123".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(post("/oauth/token")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "password")
                        .param("username", "leia@gmail.com")
                        .param("password", "123456"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access_token").isNotEmpty())
                .andExpect(jsonPath("$.token_type").value("bearer"))
                .andExpect(jsonPath("$.scope").value("read write"));
    }

    @Test
    void tokenEndpointShouldRejectInvalidClientCredentials() throws Exception {
        String basicAuth = "Basic " + Base64.getEncoder()
                .encodeToString("wrong:secret".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(post("/oauth/token")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "password")
                        .param("username", "leia@gmail.com")
                        .param("password", "123456"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("invalid_client"));
    }

    @Test
    void tokenEndpointShouldRejectInvalidUserPassword() throws Exception {
        User user = new User(1L, "Leia Red", "leia@gmail.com", passwordEncoder.encode("123456"));
        when(userFeingClient.findByEmail("leia@gmail.com")).thenReturn(ResponseEntity.ok(user));

        String basicAuth = "Basic " + Base64.getEncoder()
                .encodeToString("myappname123:myappsecret123".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(post("/oauth/token")
                        .header(HttpHeaders.AUTHORIZATION, basicAuth)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "password")
                        .param("username", "leia@gmail.com")
                        .param("password", "wrongpass"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_grant"));
    }
}
