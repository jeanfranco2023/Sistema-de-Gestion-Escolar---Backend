package com.colegio.shuji.usuario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.colegio.shuji.config.persistence.SupabaseAuditInterceptor;
import com.colegio.shuji.config.security.JwtAuthenticationFilter;
import com.colegio.shuji.config.security.JwtTokenProvider;
import com.colegio.shuji.shared.application.port.out.ActorActualPort;
import com.colegio.shuji.shared.application.port.out.AuditContextPort;
import com.colegio.shuji.usuario.application.dto.in.CambiarPasswordInicialRequestDto;
import com.colegio.shuji.usuario.application.dto.in.LoginRequestDto;
import com.colegio.shuji.usuario.application.dto.out.UserResponseDto;
import com.colegio.shuji.usuario.application.mapper.UserMapper;
import com.colegio.shuji.usuario.application.port.out.PasswordHashPort;
import com.colegio.shuji.usuario.application.port.out.RoleRepositoryPort;
import com.colegio.shuji.usuario.application.port.out.SessionRepositoryPort;
import com.colegio.shuji.usuario.application.port.out.TokenPort;
import com.colegio.shuji.usuario.application.port.out.UserRepositoryPort;
import com.colegio.shuji.usuario.application.service.AuthService;
import com.colegio.shuji.usuario.domain.model.Rol;
import com.colegio.shuji.usuario.domain.model.Sesion;
import com.colegio.shuji.usuario.domain.model.Usuario;
import com.colegio.shuji.usuario.infrastructure.controller.rest.AuthController;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

class PasswordExpiracionTest {
  private UserRepositoryPort userRepositoryPort;
  private RoleRepositoryPort roleRepositoryPort;
  private SessionRepositoryPort sessionRepositoryPort;
  private PasswordHashPort passwordEncoder;
  private TokenPort tokenPort;
  private UserMapper userMapper;
  private AuditContextPort auditoria;
  private AuthService authService;
  private JwtTokenProvider jwtTokenProvider;

  @BeforeEach
  void setUp() {
    SecurityContextHolder.clearContext();
    userRepositoryPort = mock(UserRepositoryPort.class);
    roleRepositoryPort = mock(RoleRepositoryPort.class);
    sessionRepositoryPort = mock(SessionRepositoryPort.class);
    passwordEncoder = mock(PasswordHashPort.class);
    tokenPort = mock(TokenPort.class);
    userMapper = mock(UserMapper.class);
    auditoria = mock(AuditContextPort.class);

    authService =
        new AuthService(
            userRepositoryPort,
            roleRepositoryPort,
            sessionRepositoryPort,
            passwordEncoder,
            tokenPort,
            userMapper,
            auditoria);

    when(passwordEncoder.matches("ClaveActual1", "HASH_OLD")).thenReturn(true);
    when(passwordEncoder.matches("ClaveNueva2", "HASH_OLD")).thenReturn(false);
    when(passwordEncoder.matches("ClaveNueva2", "HASH_NEW")).thenReturn(true);
    when(passwordEncoder.encode("ClaveNueva2")).thenReturn("HASH_NEW");
    when(tokenPort.generateRefreshToken(anyLong(), anyString())).thenReturn("ref-token");
    when(tokenPort.generateToken(anyLong(), anyString(), anyList(), any())).thenReturn("acc-token");
    when(tokenPort.getJwtExpirationMs()).thenReturn(900_000L);
    when(tokenPort.getJwtRefreshExpirationMs()).thenReturn(604_800_000L);
    when(sessionRepositoryPort.save(any())).thenAnswer(inv -> {
      Sesion s = inv.getArgument(0);
      s.setId(100L);
      return s;
    });
    when(userMapper.toResponseDto(any(Usuario.class))).thenAnswer(inv -> {
      Usuario u = inv.getArgument(0);
      return UserResponseDto.builder().id(u.getId()).username(u.getUsername()).build();
    });

    jwtTokenProvider = new JwtTokenProvider();
    ReflectionTestUtils.setField(
        jwtTokenProvider, "jwtSecret", Base64.getEncoder().encodeToString(new byte[32]));
    ReflectionTestUtils.setField(jwtTokenProvider, "jwtExpirationMs", 60_000L);
    ReflectionTestUtils.setField(jwtTokenProvider, "jwtRefreshExpirationMs", 60_000L);
    jwtTokenProvider.init();
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void claveCon91DiasExigeCambioYAlCambiarlaSeReiniciaElPlazo() throws Exception {
    Usuario usuario = Usuario.builder()
        .id(15L)
        .username("docente.vencido")
        .usuarioPassword("HASH_OLD")
        .activo(true)
        .debeCambiarPassword(false)
        .fechaUltimoCambioPassword(LocalDateTime.now().minusDays(91))
        .roles(Set.of(Rol.builder().id((short) 2).codigo("DOCENTE").build()))
        .build();

    when(userRepositoryPort.findByUsernameOrEmail("docente.vencido")).thenReturn(Optional.of(usuario));
    when(userRepositoryPort.findById(15L)).thenReturn(Optional.of(usuario));
    when(userRepositoryPort.obtenerPorId(15L)).thenReturn(Optional.of(usuario));
    when(userRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

    AuthController controller = new AuthController(
        authService, authService, authService, authService, authService, mock(ActorActualPort.class));
    var loginResp = controller.login(
        new LoginRequestDto("docente.vencido", "ClaveActual1"), new MockHttpServletRequest());
    assertNotNull(loginResp.getBody());
    assertTrue(loginResp.getBody().getMessage().toLowerCase().contains("clave vencida"));
    assertTrue(loginResp.getBody().getData().isPasswordExpirada());
    assertTrue(loginResp.getBody().getData().isDebeCambiarPassword());

    // Filtro JWT bloquea otros recursos mientras esté vencida
    var filter = new JwtAuthenticationFilter(
        jwtTokenProvider, mock(SupabaseAuditInterceptor.class), userRepositoryPort);
    String jwt = jwtTokenProvider.generateToken(15L, "docente.vencido", java.util.List.of("DOCENTE"));
    var reqBloqueado = new MockHttpServletRequest("GET", "/api/v1/usuarios/me");
    reqBloqueado.addHeader("Authorization", "Bearer " + jwt);
    var resBloqueado = new MockHttpServletResponse();
    var continuo = new AtomicBoolean(false);
    filter.doFilter(reqBloqueado, resBloqueado, (r, s) -> continuo.set(true));
    assertFalse(continuo.get());
    assertEquals(403, resBloqueado.getStatus());
    assertTrue(resBloqueado.getContentAsString().contains("PASSWORD_CHANGE_REQUIRED"));

    // Cambio de clave reinicia fechaUltimoCambioPassword
    authService.cambiarPasswordInicial(15L, new CambiarPasswordInicialRequestDto(null, "ClaveNueva2"));
    assertFalse(Boolean.TRUE.equals(usuario.getDebeCambiarPassword()));
    assertFalse(usuario.estaPasswordVencida(90, LocalDateTime.now()));

    var loginDespues = authService.login(
        new LoginRequestDto("docente.vencido", "ClaveNueva2"), "127.0.0.1", "JUnit");
    assertFalse(loginDespues.isPasswordExpirada());
    assertFalse(loginDespues.isDebeCambiarPassword());
  }

  @Test
  void claveCon89DiasIngresaNormalYPlazoEsParametrizable() throws Exception {
    Usuario usuario = Usuario.builder()
        .id(16L)
        .username("docente.vigente")
        .usuarioPassword("HASH_OLD")
        .activo(true)
        .debeCambiarPassword(false)
        .fechaUltimoCambioPassword(LocalDateTime.now().minusDays(89))
        .roles(Set.of(Rol.builder().id((short) 2).codigo("DOCENTE").build()))
        .build();

    when(userRepositoryPort.findByUsernameOrEmail("docente.vigente")).thenReturn(Optional.of(usuario));
    when(userRepositoryPort.obtenerPorId(16L)).thenReturn(Optional.of(usuario));

    var loginOk = authService.login(
        new LoginRequestDto("docente.vigente", "ClaveActual1"), "127.0.0.1", "JUnit");
    assertFalse(loginOk.isPasswordExpirada());
    assertFalse(loginOk.isDebeCambiarPassword());

    var filter = new JwtAuthenticationFilter(
        jwtTokenProvider, mock(SupabaseAuditInterceptor.class), userRepositoryPort);
    String jwt = jwtTokenProvider.generateToken(16L, "docente.vigente", java.util.List.of("DOCENTE"));
    var reqOk = new MockHttpServletRequest("GET", "/api/v1/usuarios/me");
    reqOk.addHeader("Authorization", "Bearer " + jwt);
    var resOk = new MockHttpServletResponse();
    var continuo = new AtomicBoolean(false);
    filter.doFilter(reqOk, resOk, (r, s) -> continuo.set(true));
    assertTrue(continuo.get());

    // Con umbral parametrizado en 60 días, 89 días sí caduca
    ReflectionTestUtils.setField(authService, "passwordExpiracionDias", 60);
    var loginParametrizado = authService.login(
        new LoginRequestDto("docente.vigente", "ClaveActual1"), "127.0.0.1", "JUnit");
    assertTrue(loginParametrizado.isPasswordExpirada());
    assertTrue(loginParametrizado.isDebeCambiarPassword());
  }
}
