package daw2a.gestioneventos.repo;

import daw2a.gestioneventos.dominio.RevokedToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;

public interface RevokedTokenRepo extends JpaRepository<RevokedToken, String> {
    boolean existsByJti(String jti);
    long deleteByExpiresAtBefore(Instant cutoff);
}
