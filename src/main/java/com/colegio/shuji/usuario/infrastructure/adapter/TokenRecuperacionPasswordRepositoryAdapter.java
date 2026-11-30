package com.colegio.shuji.usuario.infrastructure.adapter;

import com.colegio.shuji.usuario.application.port.out.TokenRecuperacionPasswordRepositoryPort;
import com.colegio.shuji.usuario.domain.model.TokenRecuperacionPassword;
import com.colegio.shuji.usuario.infrastructure.entity.TokenRecuperacionPasswordEntity;
import com.colegio.shuji.usuario.infrastructure.repository.JpaTokenRecuperacionPasswordRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TokenRecuperacionPasswordRepositoryAdapter
    implements TokenRecuperacionPasswordRepositoryPort {

  private final JpaTokenRecuperacionPasswordRepository repository;

  @Override
  public TokenRecuperacionPassword save(TokenRecuperacionPassword token) {
    TokenRecuperacionPasswordEntity entity =
        token.getId() != null
            ? repository.findById(token.getId()).orElseGet(TokenRecuperacionPasswordEntity::new)
            : new TokenRecuperacionPasswordEntity();
    entity.setUsuarioId(token.getUsuarioId());
    entity.setTokenHash(token.getTokenHash());
    entity.setFechaExpiracion(token.getFechaExpiracion());
    entity.setUsado(token.isUsado());
    entity.setFechaUso(token.getFechaUso());
    if (token.getFechaCreacion() != null) {
      entity.setFechaCreacion(token.getFechaCreacion());
    }
    TokenRecuperacionPasswordEntity saved = repository.saveAndFlush(entity);
    return toDomain(saved);
  }

  @Override
  public Optional<TokenRecuperacionPassword> findByTokenHash(String tokenHash) {
    return repository.findByTokenHash(tokenHash).map(this::toDomain);
  }

  @Override
  public long contarRecientesPorUsuario(Long usuarioId, LocalDateTime desde) {
    return repository.contarRecientesPorUsuario(usuarioId, desde);
  }

  @Override
  public void invalidarPendientesPorUsuario(Long usuarioId, LocalDateTime ahora) {
    repository.invalidarPendientesPorUsuario(usuarioId, ahora);
  }

  private TokenRecuperacionPassword toDomain(TokenRecuperacionPasswordEntity e) {
    return TokenRecuperacionPassword.builder()
        .id(e.getId())
        .usuarioId(e.getUsuarioId())
        .tokenHash(e.getTokenHash())
        .fechaExpiracion(e.getFechaExpiracion())
        .usado(e.isUsado())
        .fechaUso(e.getFechaUso())
        .fechaCreacion(e.getFechaCreacion())
        .build();
  }
}
