package com.colegio.shuji.usuario.application.service;

import com.colegio.shuji.shared.application.port.out.AuditContextPort;
import com.colegio.shuji.usuario.application.port.out.PasswordHashPort;
import com.colegio.shuji.usuario.application.port.out.RecuperacionPasswordCorreoPort;
import com.colegio.shuji.usuario.application.port.out.SessionRepositoryPort;
import com.colegio.shuji.usuario.application.port.out.TokenRecuperacionPasswordRepositoryPort;
import com.colegio.shuji.usuario.application.port.out.UserRepositoryPort;
import com.colegio.shuji.usuario.domain.exception.ReglaNegocioException;
import com.colegio.shuji.usuario.domain.model.TokenRecuperacionPassword;
import com.colegio.shuji.usuario.domain.model.Usuario;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class RecuperacionPasswordService {

  private static final SecureRandom RANDOM = new SecureRandom();

  private final UserRepositoryPort userRepositoryPort;
  private final TokenRecuperacionPasswordRepositoryPort tokenRepositoryPort;
  private final SessionRepositoryPort sessionRepositoryPort;
  private final PasswordHashPort passwordEncoder;
  private final RecuperacionPasswordCorreoPort correoPort;
  private final AuditContextPort auditoria;

  @Value("${app.security.password-reset.expiracion-minutos:30}")
  private int expiracionMinutos = 30;

  @Value("${app.security.password-reset.max-solicitudes-hora:5}")
  private int maxSolicitudesHora = 5;

  @Value("${app.frontend-url:${app.matricula-publica.frontend-url:http://localhost:4200}}")
  private String frontendUrl = "http://localhost:4200";

  public boolean solicitarRecuperacion(String identificador) {
    if (identificador == null || identificador.isBlank()) {
      return false;
    }
    var usuarioOpt = userRepositoryPort.findByUsernameOrEmail(identificador.trim());
    if (usuarioOpt.isEmpty() || !usuarioOpt.get().estaActivo()) {
      return false;
    }
    Usuario usuario = usuarioOpt.get();
    LocalDateTime ahora = LocalDateTime.now();
    long recientes = tokenRepositoryPort.contarRecientesPorUsuario(usuario.getId(), ahora.minusHours(1));
    if (recientes >= Math.max(1, maxSolicitudesHora)) {
      log.warn("Límite de solicitudes de recuperación alcanzado para usuario ID {}", usuario.getId());
      return false;
    }

    String tokenPlano = generarTokenSeguro();
    String tokenHash = sha256Hex(tokenPlano);

    tokenRepositoryPort.invalidarPendientesPorUsuario(usuario.getId(), ahora);
    TokenRecuperacionPassword token =
        TokenRecuperacionPassword.builder()
            .usuarioId(usuario.getId())
            .tokenHash(tokenHash)
            .fechaExpiracion(ahora.plusMinutes(Math.max(5, expiracionMinutos)))
            .usado(false)
            .fechaCreacion(ahora)
            .build();
    tokenRepositoryPort.save(token);

    String base =
        frontendUrl == null || frontendUrl.isBlank() ? "http://localhost:4200" : frontendUrl.trim();
    if (base.endsWith("/")) {
      base = base.substring(0, base.length() - 1);
    }
    String enlace = base + "/auth/restablecer-password?token=" + tokenPlano;

    try {
      return correoPort.enviarEnlaceRecuperacion(
          usuario.getEmail(),
          usuario.getUsername(),
          enlace,
          Math.max(5, expiracionMinutos));
    } catch (RuntimeException ex) {
      log.warn("Fallo no bloqueante al enviar correo de recuperación: {}", ex.getMessage());
      return false;
    }
  }

  public void restablecerPassword(String tokenPlano, String nuevoPassword) {
    if (tokenPlano == null || tokenPlano.isBlank()) {
      throw new ReglaNegocioException("El enlace de recuperación es inválido o ha expirado.");
    }
    validarFortalezaPassword(nuevoPassword);

    String tokenHash = sha256Hex(tokenPlano.trim());
    TokenRecuperacionPassword token =
        tokenRepositoryPort
            .findByTokenHash(tokenHash)
            .orElseThrow(
                () ->
                    new ReglaNegocioException(
                        "El enlace de recuperación es inválido o ha expirado."));

    LocalDateTime ahora = LocalDateTime.now();
    if (token.isUsado() || token.estaExpirado(ahora)) {
      throw new ReglaNegocioException("El enlace de recuperación es inválido o ha expirado.");
    }

    Usuario usuario =
        userRepositoryPort
            .findById(token.getUsuarioId())
            .orElseThrow(
                () ->
                    new ReglaNegocioException(
                        "El enlace de recuperación es inválido o ha expirado."));
    if (!usuario.estaActivo()) {
      throw new ReglaNegocioException("La cuenta de usuario se encuentra desactivada.");
    }

    if (passwordEncoder.matches(nuevoPassword, usuario.getUsuarioPassword())) {
      throw new ReglaNegocioException("La nueva contraseña no puede ser igual a la actual.");
    }

    auditoria.setCurrentUserId(usuario.getId());
    usuario.cambiarPassword(passwordEncoder.encode(nuevoPassword));
    usuario.completarCambioPasswordInicial();
    userRepositoryPort.save(usuario);

    token.marcarUsado(ahora);
    tokenRepositoryPort.save(token);
    sessionRepositoryPort.deleteByUsuarioId(usuario.getId());
  }

  private void validarFortalezaPassword(String password) {
    if (password == null
        || password.length() < 8
        || !password.matches(".*[A-Z].*")
        || !password.matches(".*[a-z].*")
        || !password.matches(".*[0-9].*")) {
      throw new ReglaNegocioException(
          "La contraseña debe tener al menos 8 caracteres, una mayúscula, una minúscula y un número.");
    }
  }

  private static String generarTokenSeguro() {
    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  static String sha256Hex(String valor) {
    try {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      byte[] digest = md.digest(valor.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException("SHA-256 no disponible", ex);
    }
  }
}
