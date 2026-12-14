package daw2a.gestioneventos.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import daw2a.gestioneventos.dominio.Evento;
import daw2a.gestioneventos.dominio.Participante;
import daw2a.gestioneventos.dto.ParticipanteRequestDTO;
import daw2a.gestioneventos.security.JwtAuthenticationFilter;
import daw2a.gestioneventos.servicio.ParticipanteServicio;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ParticipanteControlador.class)
@AutoConfigureMockMvc(addFilters = false)
class ParticipanteControladorTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ParticipanteServicio participanteServicio;

    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void listShouldReturnParticipantes() throws Exception {
        Participante p = Participante.builder().id(1L).nombre("Alice").usuario("alice01").contrasenia("secret").build();
        when(participanteServicio.listarParticipantes()).thenReturn(List.of(p));

        mockMvc.perform(get("/api/v1/participantes").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1));
    }

    @Test
    void createShouldReturnCreated() throws Exception {
        ParticipanteRequestDTO in = new ParticipanteRequestDTO("Alice", "alice01", "secret123", 1L);
        Evento evento = Evento.builder().id(1L).nombre("Conf").build();
        Participante saved = Participante.builder().id(7L).nombre("Alice").usuario("alice01").contrasenia("hash").evento(evento).build();
        when(participanteServicio.crearParticipanteDesdeDTO(any(ParticipanteRequestDTO.class))).thenReturn(saved);

        mockMvc.perform(post("/api/v1/participantes")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(in)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7));
    }
}
