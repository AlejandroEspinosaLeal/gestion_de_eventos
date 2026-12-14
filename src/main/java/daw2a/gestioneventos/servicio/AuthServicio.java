package daw2a.gestioneventos.servicio;

import daw2a.gestioneventos.dominio.Rol;
import daw2a.gestioneventos.dominio.Usuario;
import daw2a.gestioneventos.dto.AuthResponseDTO;
import daw2a.gestioneventos.dto.LoginRequestDTO;
import daw2a.gestioneventos.dto.RegisterRequestDTO;
import daw2a.gestioneventos.dto.UsuarioResponseDTO;
import daw2a.gestioneventos.exception.UsuarioDuplicadoException;
import daw2a.gestioneventos.repo.UsuarioRepo;
import daw2a.gestioneventos.security.JwtService;
import daw2a.gestioneventos.security.TokenRevocationService;
import io.jsonwebtoken.Claims;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthServicio {

    private final UsuarioRepo usuarioRepo;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final TokenRevocationService tokenRevocationService;

    public AuthServicio(
            UsuarioRepo usuarioRepo,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            TokenRevocationService tokenRevocationService) {
        this.usuarioRepo = usuarioRepo;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.tokenRevocationService = tokenRevocationService;
    }

    @Transactional
    public AuthResponseDTO register(RegisterRequestDTO dto) {
        String username = dto.getUsername().trim();
        String email = dto.getEmail().trim().toLowerCase();

        if (usuarioRepo.existsByUsername(username)) {
            throw new UsuarioDuplicadoException("El nombre de usuario ya está registrado: " + username);
        }
        if (usuarioRepo.existsByEmail(email)) {
            throw new UsuarioDuplicadoException("El email ya está registrado: " + email);
        }

        Rol rolAsignado = dto.getRol() != null ? dto.getRol() : Rol.PARTICIPANTE;

        Usuario usuario = Usuario.builder()
                .username(username)
                .email(email)
                .password(passwordEncoder.encode(dto.getPassword()))
                .rol(rolAsignado)
                .enabled(true)
                .build();

        Usuario guardado = usuarioRepo.save(usuario);
        return buildAuthResponse(guardado);
    }

    public AuthResponseDTO login(LoginRequestDTO dto) {
        String identifier = dto.getUsername().trim();
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(identifier, dto.getPassword())
        );

        Usuario usuario = usuarioRepo.findByUsername(authentication.getName())
                .orElseThrow(() -> new BadCredentialsException("Credenciales inválidas"));

        return buildAuthResponse(usuario);
    }

    @Transactional(readOnly = true)
    public UsuarioResponseDTO me(String username) {
        Usuario usuario = usuarioRepo.findByUsername(username)
                .orElseThrow(() -> new BadCredentialsException("Usuario autenticado no encontrado"));
        return toUsuarioDTO(usuario);
    }

    @Transactional
    public void logout(String bearerHeader) {
        if (bearerHeader == null || !bearerHeader.startsWith("Bearer ")) {
            throw new BadCredentialsException("Token Bearer ausente en la petición");
        }
        String token = bearerHeader.substring("Bearer ".length()).trim();
        Claims claims = jwtService.parseAndValidate(token);
        tokenRevocationService.revoke(
                jwtService.extractJti(claims),
                jwtService.extractExpiration(claims)
        );
    }

    private AuthResponseDTO buildAuthResponse(Usuario usuario) {
        JwtService.GeneratedToken generated = jwtService.generateToken(usuario);
        return AuthResponseDTO.builder()
                .token(generated.token())
                .tokenType("Bearer")
                .expiresAt(generated.expiresAt())
                .usuario(toUsuarioDTO(usuario))
                .build();
    }

    private UsuarioResponseDTO toUsuarioDTO(Usuario usuario) {
        return UsuarioResponseDTO.builder()
                .id(usuario.getId())
                .username(usuario.getUsername())
                .email(usuario.getEmail())
                .rol(usuario.getRol())
                .build();
    }
}
