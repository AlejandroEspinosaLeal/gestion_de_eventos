package daw2a.gestioneventos.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import daw2a.gestioneventos.dominio.Rol;
import daw2a.gestioneventos.dto.LoginRequestDTO;
import daw2a.gestioneventos.dto.OrganizadorRequestDTO;
import daw2a.gestioneventos.dto.RegisterRequestDTO;
import daw2a.gestioneventos.repo.EventoRepo;
import daw2a.gestioneventos.repo.OrganizadorRepo;
import daw2a.gestioneventos.repo.RevokedTokenRepo;
import daw2a.gestioneventos.repo.UsuarioRepo;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AuthSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UsuarioRepo usuarioRepo;

    @Autowired
    private RevokedTokenRepo revokedTokenRepo;

    @Autowired
    private EventoRepo eventoRepo;

    @Autowired
    private OrganizadorRepo organizadorRepo;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void cleanDatabase() {
        eventoRepo.deleteAll();
        organizadorRepo.deleteAll();
        revokedTokenRepo.deleteAll();
        usuarioRepo.deleteAll();
    }

    @Test
    void registerLoginMeAndLogoutWithJtiRevocationShouldWorkEndToEnd() throws Exception {
        // 1. Register default role (PARTICIPANTE)
        RegisterRequestDTO reg = new RegisterRequestDTO("ana_part", "ana@example.com", "Password123!", null);
        MvcResult regResult = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.usuario.username").value("ana_part"))
                .andExpect(jsonPath("$.usuario.email").value("ana@example.com"))
                .andExpect(jsonPath("$.usuario.rol").value("PARTICIPANTE"))
                .andExpect(jsonPath("$.usuario.password").doesNotExist())
                .andReturn();

        // 2. Duplicate register -> 409 Conflict
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        // 3. Login -> 200 OK with valid signed JWT (sub, roles, exp, jti)
        LoginRequestDTO login = new LoginRequestDTO("ana_part", "Password123!");
        MvcResult loginResult = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.usuario.username").value("ana_part"))
                .andReturn();

        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String token = loginJson.get("token").asText();

        Claims claims = jwtService.parseAndValidate(token);
        assertThat(claims.getSubject()).isEqualTo("ana_part");
        assertThat(claims.getId()).isNotBlank();
        assertThat(claims.getExpiration()).isNotNull();
        @SuppressWarnings("unchecked")
        List<String> roles = claims.get("roles", List.class);
        assertThat(roles).contains("ROLE_PARTICIPANTE");

        // 4. GET /auth/me with Bearer token -> 200 OK, no password exposed
        mockMvc.perform(get("/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ana_part"))
                .andExpect(jsonPath("$.email").value("ana@example.com"))
                .andExpect(jsonPath("$.rol").value("PARTICIPANTE"))
                .andExpect(jsonPath("$.password").doesNotExist());

        // 5. POST /auth/logout -> 200 OK and revokes JTI in DB
        mockMvc.perform(post("/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").isNotEmpty());

        assertThat(revokedTokenRepo.existsByJti(claims.getId())).isTrue();

        // 6. Reusing revoked token -> 401 Unauthorized
        mockMvc.perform(get("/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void loginWithWrongPasswordAndInvalidTokenShouldReturn401() throws Exception {
        registerAndGetToken("luis_user", "luis@example.com", "SecretPass1!", Rol.PARTICIPANTE);

        LoginRequestDTO badLogin = new LoginRequestDTO("luis_user", "WrongPass999!");
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badLogin)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/v1/eventos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token.falso.invalido"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/v1/eventos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void roleAuthorizationShouldAllowOrganizadorCrudAndForbidParticipanteWrites() throws Exception {
        String orgToken = registerAndGetToken("org_admin", "org@example.com", "Organizador123!", Rol.ORGANIZADOR);
        String partToken = registerAndGetToken("part_user", "part@example.com", "Participante123!", Rol.PARTICIPANTE);

        // ORGANIZADOR creates an Organizador -> 201
        MvcResult orgRes = mockMvc.perform(post("/api/v1/organizadores")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + orgToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new OrganizadorRequestDTO("Asociación Tech"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andReturn();
        Long organizadorId = objectMapper.readTree(orgRes.getResponse().getContentAsString()).get("id").asLong();

        // ORGANIZADOR creates an Evento -> 201
        String eventoPayload = String.format(
                "{\"nombre\":\"Conf Java 25\",\"descripcion\":\"Charlas técnicas\",\"fechaInicio\":\"%s\",\"fechaFin\":\"%s\",\"organizadorId\":%d}",
                LocalDateTime.now().plusDays(10).withNano(0),
                LocalDateTime.now().plusDays(11).withNano(0),
                organizadorId
        );
        MvcResult evRes = mockMvc.perform(post("/api/v1/eventos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + orgToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventoPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Conf Java 25"))
                .andReturn();
        Long eventoId = objectMapper.readTree(evRes.getResponse().getContentAsString()).get("id").asLong();

        // PARTICIPANTE can read events -> 200
        mockMvc.perform(get("/api/v1/eventos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + partToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].nombre").value("Conf Java 25"));

        // PARTICIPANTE cannot create an Evento -> 403 Forbidden
        mockMvc.perform(post("/api/v1/eventos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + partToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventoPayload))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // PARTICIPANTE cannot update an Evento -> 403 Forbidden
        mockMvc.perform(put("/api/v1/eventos/" + eventoId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + partToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventoPayload))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // PARTICIPANTE cannot delete an Evento -> 403 Forbidden
        mockMvc.perform(delete("/api/v1/eventos/" + eventoId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + partToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // PARTICIPANTE cannot create an Organizador -> 403 Forbidden
        mockMvc.perform(post("/api/v1/organizadores")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + partToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new OrganizadorRequestDTO("No Permitido"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // ORGANIZADOR can update and delete the Evento -> 200 & 204
        String updatedPayload = String.format(
                "{\"nombre\":\"Conf Java 25 Actualizada\",\"descripcion\":\"Nuevas charlas\",\"fechaInicio\":\"%s\",\"fechaFin\":\"%s\",\"organizadorId\":%d}",
                LocalDateTime.now().plusDays(12).withNano(0),
                LocalDateTime.now().plusDays(13).withNano(0),
                organizadorId
        );
        mockMvc.perform(put("/api/v1/eventos/" + eventoId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + orgToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatedPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Conf Java 25 Actualizada"));

        mockMvc.perform(delete("/api/v1/eventos/" + eventoId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + orgToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void corsPreflightShouldAllowAngularOriginAndRejectUnknownOrigin() throws Exception {
        mockMvc.perform(options("/api/v1/eventos")
                        .header(HttpHeaders.ORIGIN, "http://localhost:4200")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4200"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("POST")))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, containsString("Authorization")))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, containsString("Content-Type")));

        mockMvc.perform(options("/api/v1/eventos")
                        .header(HttpHeaders.ORIGIN, "https://origen-no-autorizado.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void validationErrorsShouldReturn400ApiError() throws Exception {
        RegisterRequestDTO invalid = new RegisterRequestDTO("a", "no-es-email", "123", null);
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message", not("")));
    }

    private String registerAndGetToken(String username, String email, String password, Rol rol) throws Exception {
        RegisterRequestDTO reg = new RegisterRequestDTO(username, email, password, rol);
        MvcResult result = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
}
