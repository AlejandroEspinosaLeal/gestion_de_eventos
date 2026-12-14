package daw2a.gestioneventos.servicio;

import daw2a.gestioneventos.dominio.Evento;
import daw2a.gestioneventos.dominio.Participante;
import daw2a.gestioneventos.dto.ParticipanteRequestDTO;
import daw2a.gestioneventos.exception.EventoNoEncontradoException;
import daw2a.gestioneventos.repo.EventoRepo;
import daw2a.gestioneventos.repo.ParticipanteRepo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ParticipanteServicio {
    private final ParticipanteRepo participanteRepo;
    private final EventoRepo eventoRepo;
    private final PasswordEncoder passwordEncoder;

    public ParticipanteServicio(ParticipanteRepo participanteRepo) {
        this(participanteRepo, null, null);
    }

    @Autowired
    public ParticipanteServicio(
            ParticipanteRepo participanteRepo,
            EventoRepo eventoRepo,
            PasswordEncoder passwordEncoder) {
        this.participanteRepo = participanteRepo;
        this.eventoRepo = eventoRepo;
        this.passwordEncoder = passwordEncoder;
    }

    public List<Participante> listarParticipantes() {
        return participanteRepo.findAll();
    }

    public Participante obtenerPorId(Long id) {
        return participanteRepo.findById(id).orElse(null);
    }

    public Participante crearParticipante(Participante participante) {
        return participanteRepo.save(participante);
    }

    public Participante crearParticipanteDesdeDTO(ParticipanteRequestDTO dto) {
        Evento evento = eventoRepo.findById(dto.getEventoId())
                .orElseThrow(() -> new EventoNoEncontradoException(dto.getEventoId()));
        String passwordHash = passwordEncoder != null
                ? passwordEncoder.encode(dto.getContrasenia())
                : dto.getContrasenia();
        Participante participante = Participante.builder()
                .nombre(dto.getNombre().trim())
                .usuario(dto.getUsuario().trim())
                .contrasenia(passwordHash)
                .evento(evento)
                .build();
        return participanteRepo.save(participante);
    }
}
