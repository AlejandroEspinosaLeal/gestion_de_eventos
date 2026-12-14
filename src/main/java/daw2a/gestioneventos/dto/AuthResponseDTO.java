package daw2a.gestioneventos.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

@Getter
@Builder
@AllArgsConstructor
public class AuthResponseDTO {
    private final String token;
    private final String tokenType;
    private final Instant expiresAt;
    private final UsuarioResponseDTO usuario;
}
