package daw2a.gestioneventos.contract;

import com.fasterxml.jackson.databind.ObjectMapper;
import daw2a.gestioneventos.dominio.Rol;
import daw2a.gestioneventos.dto.RegisterRequestDTO;
import daw2a.gestioneventos.repo.RevokedTokenRepo;
import daw2a.gestioneventos.repo.UsuarioRepo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OpenApiContractConformityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepo usuarioRepo;

    @Autowired
    private RevokedTokenRepo revokedTokenRepo;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void clean() {
        revokedTokenRepo.deleteAll();
        usuarioRepo.deleteAll();
    }

    @Test
    void openApiContractShouldDeclareAuthSliceJwtSecurityAndErrors() throws Exception {
        ClassPathResource contract = new ClassPathResource("static/api-docs/gestioneventos-v1.yaml");
        assertThat(contract.exists()).isTrue();

        String yaml = new String(contract.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(yaml)
                .contains("openapi: 3.1.0")
                .contains("/auth/register:")
                .contains("/auth/login:")
                .contains("/auth/me:")
                .contains("/auth/logout:")
                .contains("/api/v1/eventos:")
                .contains("bearerAuth:")
                .contains("bearerFormat: JWT")
                .contains("AuthResponseDTO:")
                .contains("ApiError:")
                .contains("'401':")
                .contains("'403':");
    }

    @Test
    void mockMvcHappyPathAndErrorResponsesShouldConformToContractSchemas() throws Exception {
        // Flujo correcto del slice: POST /auth/register -> 201 con AuthResponseDTO
        RegisterRequestDTO valid = new RegisterRequestDTO("contrato_user", "contrato@example.com", "Password123!", Rol.PARTICIPANTE);
        MvcResult regResult = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(valid)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andExpect(jsonPath("$.usuario.id").isNumber())
                .andExpect(jsonPath("$.usuario.username").value("contrato_user"))
                .andExpect(jsonPath("$.usuario.email").value("contrato@example.com"))
                .andExpect(jsonPath("$.usuario.rol").value("PARTICIPANTE"))
                .andReturn();

        String token = objectMapper.readTree(regResult.getResponse().getContentAsString()).get("token").asText();

        // Flujo correcto: GET /auth/me -> 200 con UsuarioResponseDTO
        mockMvc.perform(get("/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.username").value("contrato_user"))
                .andExpect(jsonPath("$.email").value("contrato@example.com"))
                .andExpect(jsonPath("$.rol").value("PARTICIPANTE"));

        // Flujo de error 401 sin token -> ApiError conforme al contrato
        mockMvc.perform(get("/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.path").value("/auth/me"));

        // Flujo de error 403 por rol insuficiente -> ApiError conforme al contrato
        mockMvc.perform(post("/api/v1/organizadores")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Org Prohibida\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.path").value("/api/v1/organizadores"));
    }
}
