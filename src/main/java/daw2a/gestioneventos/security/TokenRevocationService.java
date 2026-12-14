package daw2a.gestioneventos.security;

import daw2a.gestioneventos.dominio.RevokedToken;
import daw2a.gestioneventos.repo.RevokedTokenRepo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class TokenRevocationService {

    private final RevokedTokenRepo revokedTokenRepo;

    public TokenRevocationService(RevokedTokenRepo revokedTokenRepo) {
        this.revokedTokenRepo = revokedTokenRepo;
    }

    @Transactional
    public void revoke(String jti, Instant expiresAt) {
        if (jti == null || jti.isBlank()) {
            return;
        }
        if (!revokedTokenRepo.existsByJti(jti)) {
            revokedTokenRepo.save(RevokedToken.builder()
                    .jti(jti)
                    .expiresAt(expiresAt != null ? expiresAt : Instant.now())
                    .build());
        }
    }

    @Transactional(readOnly = true)
    public boolean isRevoked(String jti) {
        if (jti == null || jti.isBlank()) {
            return true;
        }
        return revokedTokenRepo.existsByJti(jti);
    }

    @Transactional
    public long purgeExpired() {
        return revokedTokenRepo.deleteByExpiresAtBefore(Instant.now());
    }
}
