package com.colegio.shuji.usuario.infrastructure.repository;

import com.colegio.shuji.usuario.infrastructure.entity.TokenRecuperacionPasswordEntity;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JpaTokenRecuperacionPasswordRepository
    extends JpaRepository<TokenRecuperacionPasswordEntity, Long> {

  Optional<TokenRecuperacionPasswordEntity> findByTokenHash(String tokenHash);

  @Query("""
      select count(t) from TokenRecuperacionPasswordEntity t
      where t.usuarioId = :usuarioId and t.fechaCreacion >= :desde
      """)
  long contarRecientesPorUsuario(
      @Param("usuarioId") Long usuarioId, @Param("desde") LocalDateTime desde);

  @Modifying
  @Query("""
      update TokenRecuperacionPasswordEntity t
      set t.usado = true, t.fechaUso = :ahora
      where t.usuarioId = :usuarioId and t.usado = false
      """)
  void invalidarPendientesPorUsuario(
      @Param("usuarioId") Long usuarioId, @Param("ahora") LocalDateTime ahora);
}
