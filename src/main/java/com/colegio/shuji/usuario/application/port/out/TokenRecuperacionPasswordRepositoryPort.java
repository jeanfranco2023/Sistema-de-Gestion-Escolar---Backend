package com.colegio.shuji.usuario.application.port.out;

import com.colegio.shuji.usuario.domain.model.TokenRecuperacionPassword;
import java.time.LocalDateTime;
import java.util.Optional;

public interface TokenRecuperacionPasswordRepositoryPort {
  TokenRecuperacionPassword save(TokenRecuperacionPassword token);

  Optional<TokenRecuperacionPassword> findByTokenHash(String tokenHash);

  long contarRecientesPorUsuario(Long usuarioId, LocalDateTime desde);

  void invalidarPendientesPorUsuario(Long usuarioId, LocalDateTime ahora);
}
