package com.colegio.shuji.usuario.infrastructure.controller.rest;

import com.colegio.shuji.shared.application.dto.ApiResponse;
import com.colegio.shuji.shared.application.port.out.ActorActualPort;
import com.colegio.shuji.usuario.application.dto.in.CambiarPasswordInicialRequestDto;
import com.colegio.shuji.usuario.application.dto.in.LoginRequestDto;
import com.colegio.shuji.usuario.application.dto.in.RefreshTokenRequestDto;
import com.colegio.shuji.usuario.application.dto.in.RegisterUserRequestDto;
import com.colegio.shuji.usuario.application.dto.out.AuthResponseDto;
import com.colegio.shuji.usuario.application.dto.out.UserResponseDto;
import com.colegio.shuji.usuario.application.port.in.CambiarPasswordInicialUseCase;
import com.colegio.shuji.usuario.application.port.in.LoginUseCase;
import com.colegio.shuji.usuario.application.port.in.LogoutUseCase;
import com.colegio.shuji.usuario.application.port.in.RefreshTokenUseCase;
import com.colegio.shuji.usuario.application.port.in.RegisterUserUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Controlador REST para operaciones de autenticación, registro y renovación de tokens. */
@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(
    name = "Autenticación",
    description = "Endpoints de autenticación, registro y gestión de sesiones con JWT")
public class AuthController {

  private final LoginUseCase loginUseCase;
  private final RegisterUserUseCase registerUserUseCase;
  private final RefreshTokenUseCase refreshTokenUseCase;
  private final CambiarPasswordInicialUseCase cambiarPasswordInicialUseCase;
  private final LogoutUseCase logoutUseCase;
  private final ActorActualPort actorActualPort;

  @Value("${app.security.behind-trusted-proxy:false}")
  private boolean behindTrustedProxy;

  @Operation(
      summary = "Iniciar sesión",
      description = "Valida credenciales y retorna Access Token y Refresh Token")
  @PostMapping("/login")
  @PreAuthorize("permitAll()")
  public ResponseEntity<ApiResponse<AuthResponseDto>> login(
      @Valid @RequestBody LoginRequestDto loginRequest, HttpServletRequest request) {

    request.setAttribute("AUDIT_ATTEMPTED_USERNAME", loginRequest.getUsername());
    String ipAddress = extractClientIp(request);
    String userAgent = request.getHeader("User-Agent");

    AuthResponseDto response = loginUseCase.login(loginRequest, ipAddress, userAgent);
    String msg = response.isPasswordExpirada()
        ? "Clave vencida: debe actualizar su contraseña para continuar"
        : "Inicio de sesión exitoso";
    return ResponseEntity.ok(ApiResponse.ok(response, msg));
  }

  @Operation(
      summary = "Registrar nuevo usuario",
      description = "Crea una nueva cuenta de usuario con roles institucionales")
  @PostMapping("/register")
  @PreAuthorize("permitAll()")
  public ResponseEntity<ApiResponse<UserResponseDto>> register(
      @Valid @RequestBody RegisterUserRequestDto registerRequest) {

    UserResponseDto response = registerUserUseCase.register(registerRequest);
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ApiResponse.created(response, "Usuario registrado exitosamente en el sistema"));
  }

  @Operation(
      summary = "Renovar token de acceso",
      description = "Genera un nuevo Access Token a partir de un Refresh Token válido")
  @PostMapping("/refresh")
  @PreAuthorize("permitAll()")
  public ResponseEntity<ApiResponse<AuthResponseDto>> refresh(
      @Valid @RequestBody RefreshTokenRequestDto refreshRequest, HttpServletRequest request) {

    String ipAddress = extractClientIp(request);
    String userAgent = request.getHeader("User-Agent");

    AuthResponseDto response =
        refreshTokenUseCase.refreshToken(refreshRequest, ipAddress, userAgent);
    return ResponseEntity.ok(ApiResponse.ok(response, "Token de acceso renovado exitosamente"));
  }

  @Operation(
      summary = "Cambiar contraseña inicial obligatoria",
      description = "Permite al usuario autenticado por primera vez cambiar su contraseña temporal por una definitiva")
  @PostMapping("/cambiar-password-inicial")
  @PreAuthorize("isAuthenticated()")
  public ResponseEntity<ApiResponse<Void>> cambiarPasswordInicial(
      @Valid @RequestBody CambiarPasswordInicialRequestDto requestDto) {

    Long usuarioId = actorActualPort.usuarioId();
    cambiarPasswordInicialUseCase.cambiarPasswordInicial(usuarioId, requestDto);
    return ResponseEntity.ok(ApiResponse.ok(null, "Contraseña actualizada exitosamente"));
  }

  @Operation(
      summary = "Cerrar sesión",
      description = "Revoca la sesión activa eliminando el refresh token")
  @PostMapping("/logout")
  @PreAuthorize("permitAll()")
  public ResponseEntity<ApiResponse<Void>> logout(
      @RequestBody(required = false) RefreshTokenRequestDto requestDto) {
    if (requestDto != null && requestDto.getRefreshToken() != null && !requestDto.getRefreshToken().isBlank()) {
      logoutUseCase.logout(requestDto.getRefreshToken());
    }
    return ResponseEntity.ok(ApiResponse.ok(null, "Sesión cerrada exitosamente"));
  }

  private static final java.util.regex.Pattern IPV4_PATTERN =
      java.util.regex.Pattern.compile("^((25[0-5]|(2[0-4]|1\\d|[1-9]|)\\d)\\.?\\b){4}$");
  private static final java.util.regex.Pattern IPV6_PATTERN =
      java.util.regex.Pattern.compile("^[0-9a-fA-F:]+$");

  private String extractClientIp(HttpServletRequest request) {
    if (behindTrustedProxy) {
      String xfHeader = request.getHeader("X-Forwarded-For");
      if (xfHeader != null && !xfHeader.isBlank() && !"unknown".equalsIgnoreCase(xfHeader)) {
        String candidate = xfHeader.split(",")[0].trim();
        if (isValidIp(candidate)) {
          return candidate;
        }
      }
    }
    return request.getRemoteAddr();
  }

  private boolean isValidIp(String ip) {
    if (ip == null || ip.isBlank()) {
      return false;
    }
    return IPV4_PATTERN.matcher(ip).matches()
        || (ip.contains(":") && IPV6_PATTERN.matcher(ip).matches());
  }
}
