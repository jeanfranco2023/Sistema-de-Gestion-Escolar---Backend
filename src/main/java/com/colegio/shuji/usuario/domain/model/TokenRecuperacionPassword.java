package com.colegio.shuji.usuario.domain.model;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TokenRecuperacionPassword {
  private Long id;
  private Long usuarioId;
  private String tokenHash;
  private LocalDateTime fechaExpiracion;
  @Builder.Default private boolean usado = false;
  private LocalDateTime fechaUso;
  private LocalDateTime fechaCreacion;

  public boolean estaExpirado(LocalDateTime ahora) {
    if (fechaExpiracion == null || ahora == null) {
      return true;
    }
    return !fechaExpiracion.isAfter(ahora);
  }

  public void marcarUsado(LocalDateTime ahora) {
    this.usado = true;
    this.fechaUso = ahora;
  }
}
