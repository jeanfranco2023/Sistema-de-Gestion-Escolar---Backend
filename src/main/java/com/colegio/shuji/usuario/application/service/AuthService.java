package com.colegio.shuji.usuario.application.service;

import com.colegio.shuji.shared.application.port.out.AuditContextPort;
import com.colegio.shuji.shared.domain.exception.ResourceNotFoundException;
import com.colegio.shuji.shared.domain.exception.UnauthorizedException;
import com.colegio.shuji.usuario.application.dto.in.CambiarPasswordInicialRequestDto;
import com.colegio.shuji.usuario.application.dto.in.LoginRequestDto;
import com.colegio.shuji.usuario.application.dto.in.RefreshTokenRequestDto;
import com.colegio.shuji.usuario.application.dto.in.RegisterUserRequestDto;
import com.colegio.shuji.usuario.application.dto.out.AuthResponseDto;
import com.colegio.shuji.usuario.application.dto.out.UserResponseDto;
import com.colegio.shuji.usuario.application.mapper.UserMapper;
import com.colegio.shuji.usuario.application.port.in.CambiarPasswordInicialUseCase;
import com.colegio.shuji.usuario.application.port.in.LoginUseCase;
import com.colegio.shuji.usuario.application.port.in.LogoutUseCase;
import com.colegio.shuji.usuario.application.port.in.RefreshTokenUseCase;
import com.colegio.shuji.usuario.application.port.in.RegisterUserUseCase;
import com.colegio.shuji.usuario.application.port.out.PasswordHashPort;
import com.colegio.shuji.usuario.application.port.out.RoleRepositoryPort;
import com.colegio.shuji.usuario.application.port.out.SessionRepositoryPort;
import com.colegio.shuji.usuario.application.port.out.TokenPort;
import com.colegio.shuji.usuario.application.port.out.UserRepositoryPort;
import com.colegio.shuji.usuario.domain.exception.InvalidCredentialsException;
import com.colegio.shuji.usuario.domain.exception.ReglaNegocioException;
import com.colegio.shuji.usuario.domain.exception.UserAlreadyExistsException;
import com.colegio.shuji.usuario.domain.model.Rol;
import com.colegio.shuji.usuario.domain.model.Sesion;
import com.colegio.shuji.usuario.domain.model.Usuario;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Servicio orquestador central de Autenticación y Seguridad. Implementa los Casos de Uso del módulo
 * y orquesta puertos de salida y criptografía.
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class AuthService implements LoginUseCase, RegisterUserUseCase, RefreshTokenUseCase, CambiarPasswordInicialUseCase, LogoutUseCase {

  private final UserRepositoryPort userRepositoryPort;
  private final RoleRepositoryPort roleRepositoryPort;
  private final SessionRepositoryPort sessionRepositoryPort;
  private final PasswordHashPort passwordEncoder;
  private final TokenPort jwtTokenProvider;
  private final UserMapper userMapper;
  private final AuditContextPort auditoria;

  @org.springframework.beans.factory.annotation.Value("${app.security.password.expiracion-dias:90}")
  private int passwordExpiracionDias = 90;

  @Override
  public AuthResponseDto login(LoginRequestDto loginRequest, String ipAddress, String userAgent) {
    log.info("Intento de inicio de sesión para el usuario/email: {}", loginRequest.getUsername());

    Usuario usuario =
        userRepositoryPort
            .findByUsernameOrEmail(loginRequest.getUsername())
            .orElseThrow(InvalidCredentialsException::new);

    if (!passwordEncoder.matches(loginRequest.getPassword(), usuario.getUsuarioPassword())) {
      log.warn("Contraseña incorrecta para el usuario: {}", loginRequest.getUsername());
      throw new InvalidCredentialsException();
    }

    if (!usuario.estaActivo()) {
      log.warn("Intento de acceso para usuario desactivado: {}", loginRequest.getUsername());
      throw new UnauthorizedException(
          "La cuenta de usuario se encuentra desactivada. Contacte a Dirección.");
    }

    // Configurar variable de auditoría para la transacción
    auditoria.setCurrentUserId(usuario.getId());

    List<String> roles = usuario.getRoles().stream().map(Rol::getCodigo).toList();

    String refreshToken =
        jwtTokenProvider.generateRefreshToken(usuario.getId(), usuario.getUsername());

    String tokenHash = hashToken(refreshToken);
    long refreshExpirationMs = jwtTokenProvider.getJwtRefreshExpirationMs();
    LocalDateTime expiresAt = LocalDateTime.now().plusSeconds(refreshExpirationMs / 1000);

    Sesion sesion =
        Sesion.builder()
            .usuarioId(usuario.getId())
            .tokenHash(tokenHash)
            .ipAddress(ipAddress)
            .userAgent(userAgent)
            .fechaExpiracion(expiresAt)
            .fechaCreacion(LocalDateTime.now())
            .build();

    Sesion sesionGuardada = sessionRepositoryPort.save(sesion);
    Long sessionId = sesionGuardada != null ? sesionGuardada.getId() : null;

    String accessToken =
        jwtTokenProvider.generateToken(usuario.getId(), usuario.getUsername(), roles, sessionId);

    log.info(
        "Inicio de sesión exitoso para usuario: {} (ID: {})",
        usuario.getUsername(),
        usuario.getId());

    boolean passwordExpirada =
        usuario.estaPasswordVencida(passwordExpiracionDias, LocalDateTime.now());
    boolean debeCambiar = Boolean.TRUE.equals(usuario.getDebeCambiarPassword()) || passwordExpirada;

    return AuthResponseDto.builder()
        .accessToken(accessToken)
        .refreshToken(refreshToken)
        .tokenType("Bearer")
        .expiresIn(jwtTokenProvider.getJwtExpirationMs())
        .debeCambiarPassword(debeCambiar)
        .passwordExpirada(passwordExpirada)
        .user(userMapper.toResponseDto(usuario))
        .build();
  }

  @Override
  public UserResponseDto register(RegisterUserRequestDto registerRequest) {
    log.warn("Se rechazó un intento de registro público no habilitado");
    throw new ReglaNegocioException(
        "El registro público no está habilitado; las cuentas se crean mediante matrícula o por Dirección.");
  }

  @Override
  public UserResponseDto registrarPorDireccion(RegisterUserRequestDto request) {
    log.info("Registrando nuevo usuario administrativo por Dirección: {}", request.getUsername());

    validarNoRolApoderado(request.getRoles());
    if (request.getRoles() == null || request.getRoles().isEmpty()) {
      throw new ReglaNegocioException("Debe especificar al menos un rol institucional para la creación del usuario");
    }
    validarDniObligatorioDocente(request.getRoles(), request.getDni());

    if (userRepositoryPort.existsByUsername(request.getUsername())) {
      throw new UserAlreadyExistsException("nombre de usuario", request.getUsername());
    }

    if (userRepositoryPort.existsByEmail(request.getEmail())) {
      throw new UserAlreadyExistsException("correo electrónico", request.getEmail());
    }

    if (request.getDni() != null && userRepositoryPort.existsByDni(request.getDni())) {
      throw new UserAlreadyExistsException("DNI", request.getDni());
    }

    List<Rol> roles = roleRepositoryPort.findByCodigoIn(request.getRoles());
    if (roles.isEmpty()) {
      throw new ResourceNotFoundException(
          "Ninguno de los roles solicitados fue encontrado en el catálogo institucional.");
    }

    String plainPassword = request.getPassword();
    if (plainPassword == null || plainPassword.isBlank()) {
      plainPassword = generarPasswordTemporal();
    }

    Usuario usuario = userMapper.toDomain(request);
    usuario.registrar(
        passwordEncoder.encode(plainPassword),
        new HashSet<>(roles),
        LocalDateTime.now());
    usuario.marcarCambioPasswordInicialPendiente();

    Usuario usuarioGuardado = userRepositoryPort.save(usuario);
    log.info(
        "Usuario institucional creado por Dirección con ID: {} y roles: {}",
        usuarioGuardado.getId(),
        request.getRoles());

    return userMapper.toResponseDto(usuarioGuardado);
  }

  @Override
  public AuthResponseDto refreshToken(
      RefreshTokenRequestDto refreshTokenRequest, String ipAddress, String userAgent) {
    String refreshToken = refreshTokenRequest.getRefreshToken();

    if (!jwtTokenProvider.validateRefreshToken(refreshToken)) {
      throw new UnauthorizedException("El token de refresco no es válido o ha expirado.");
    }

    String tokenHash = hashToken(refreshToken);
    Sesion sesion =
        sessionRepositoryPort
            .findByTokenHash(tokenHash)
            .orElseThrow(() -> new UnauthorizedException("Sesión no encontrada o token revocado."));

    if (sesion.estaExpirada(LocalDateTime.now())) {
      sessionRepositoryPort.deleteByUsuarioId(sesion.getUsuarioId());
      throw new UnauthorizedException("La sesión ha expirado. Por favor inicie sesión nuevamente.");
    }

    Usuario usuario =
        userRepositoryPort
            .findById(sesion.getUsuarioId())
            .orElseThrow(
                () -> new UnauthorizedException("Usuario asociado a la sesión no encontrado."));

    if (!usuario.estaActivo()) {
      throw new UnauthorizedException("La cuenta de usuario se encuentra desactivada.");
    }

    // Configurar variable de auditoría para la transacción
    auditoria.setCurrentUserId(usuario.getId());

    List<String> roles = usuario.getRoles().stream().map(Rol::getCodigo).toList();

    // Rotación segura de refresh token
    String newRefreshToken =
        jwtTokenProvider.generateRefreshToken(usuario.getId(), usuario.getUsername());

    var ahora = LocalDateTime.now();
    sesion.renovar(
        hashToken(newRefreshToken),
        ipAddress,
        userAgent,
        ahora,
        ahora.plusSeconds(jwtTokenProvider.getJwtRefreshExpirationMs() / 1000));
    Sesion sesionGuardada = sessionRepositoryPort.save(sesion);
    Long sessionId = sesionGuardada != null ? sesionGuardada.getId() : sesion.getId();

    String newAccessToken =
        jwtTokenProvider.generateToken(usuario.getId(), usuario.getUsername(), roles, sessionId);

    log.info("Token renovado exitosamente para usuario: {}", usuario.getUsername());

    boolean passwordExpirada = usuario.estaPasswordVencida(passwordExpiracionDias, ahora);
    boolean debeCambiar = Boolean.TRUE.equals(usuario.getDebeCambiarPassword()) || passwordExpirada;

    return AuthResponseDto.builder()
        .accessToken(newAccessToken)
        .refreshToken(newRefreshToken)
        .tokenType("Bearer")
        .expiresIn(jwtTokenProvider.getJwtExpirationMs())
        .debeCambiarPassword(debeCambiar)
        .passwordExpirada(passwordExpirada)
        .user(userMapper.toResponseDto(usuario))
        .build();
  }

  @Override
  public void cambiarPasswordInicial(Long usuarioId, CambiarPasswordInicialRequestDto request) {
    log.info("Cambiando contraseña inicial obligatoria para usuario ID: {}", usuarioId);

    Usuario usuario =
        userRepositoryPort
            .findById(usuarioId)
            .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + usuarioId));

    if (request.passwordActual() != null && !request.passwordActual().isBlank()) {
      if (!passwordEncoder.matches(request.passwordActual(), usuario.getUsuarioPassword())) {
        throw new ReglaNegocioException("La contraseña actual no es correcta");
      }
    }

    if (passwordEncoder.matches(request.nuevoPassword(), usuario.getUsuarioPassword())) {
      throw new ReglaNegocioException("La nueva contraseña no puede ser igual a la actual");
    }

    auditoria.setCurrentUserId(usuario.getId());

    usuario.cambiarPassword(passwordEncoder.encode(request.nuevoPassword()));
    usuario.completarCambioPasswordInicial();

    userRepositoryPort.save(usuario);
    log.info("Contraseña inicial actualizada exitosamente para usuario ID: {}", usuarioId);
  }

  @Override
  public void logout(String refreshToken) {
    if (refreshToken == null || refreshToken.isBlank()) {
      return;
    }
    String tokenHash = hashToken(refreshToken.trim());
    sessionRepositoryPort.deleteByTokenHash(tokenHash);
    log.info("Sesión revocada exitosamente en logout");
  }

  private void validarNoRolApoderado(Collection<String> roles) {
    if (roles != null && roles.stream().anyMatch(r -> r != null && ("APODERADO".equalsIgnoreCase(r.trim()) || "ROL_APODERADO".equalsIgnoreCase(r.trim())))) {
      throw new ReglaNegocioException(
          "Los usuarios con rol APODERADO solo se originan automáticamente mediante el flujo de matrícula confirmada");
    }
  }

  private void validarDniObligatorioDocente(Collection<String> roles, String dni) {
    boolean incluyeDocente = roles != null && roles.stream()
        .anyMatch(r -> r != null && ("DOCENTE".equalsIgnoreCase(r.trim()) || "ROL_DOCENTE".equalsIgnoreCase(r.trim())));
    if (incluyeDocente) {
      if (dni == null || !dni.trim().matches("^\\d{8}$")) {
        throw new ReglaNegocioException(
            "El DNI de 8 dígitos numéricos es obligatorio para registrar un docente.",
            "DNI_OBLIGATORIO_DOCENTE");
      }
    }
  }

  private String generarPasswordTemporal() {
    return "Shuji2026!" + UUID.randomUUID().toString().replace("-", "").substring(0, 6);
  }

  private String hashToken(String token) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byte[] encodedHash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
      StringBuilder hexString = new StringBuilder(2 * encodedHash.length);
      for (byte b : encodedHash) {
        String hex = Integer.toHexString(0xff & b);
        if (hex.length() == 1) {
          hexString.append('0');
        }
        hexString.append(hex);
      }
      return hexString.toString();
    } catch (NoSuchAlgorithmException e) {
      throw new RuntimeException("Error criptográfico al inicializar algoritmo SHA-256", e);
    }
  }
}
