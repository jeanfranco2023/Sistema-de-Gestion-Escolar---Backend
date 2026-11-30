package com.colegio.shuji.usuario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.colegio.shuji.shared.application.port.out.AuditContextPort;
import com.colegio.shuji.usuario.application.port.out.PasswordHashPort;
import com.colegio.shuji.usuario.application.port.out.RecuperacionPasswordCorreoPort;
import com.colegio.shuji.usuario.application.port.out.SessionRepositoryPort;
import com.colegio.shuji.usuario.application.port.out.TokenRecuperacionPasswordRepositoryPort;
import com.colegio.shuji.usuario.application.port.out.UserRepositoryPort;
import com.colegio.shuji.usuario.application.service.RecuperacionPasswordService;
import com.colegio.shuji.usuario.domain.exception.ReglaNegocioException;
import com.colegio.shuji.usuario.domain.model.TokenRecuperacionPassword;
import com.colegio.shuji.usuario.domain.model.Usuario;
import com.colegio.shuji.usuario.infrastructure.adapter.RecuperacionPasswordCorreoAdapter;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;

class RecuperacionPasswordTest {

  private UserRepositoryPort userRepositoryPort;
  private TokenRecuperacionPasswordRepositoryPort tokenRepositoryPort;
  private SessionRepositoryPort sessionRepositoryPort;
  private PasswordHashPort passwordEncoder;
  private RecuperacionPasswordCorreoPort correoPort;
  private AuditContextPort auditoria;
  private RecuperacionPasswordService service;

  private final Map<String, TokenRecuperacionPassword> tokensPorHash = new HashMap<>();

  @BeforeEach
  void setUp() {
    userRepositoryPort = mock(UserRepositoryPort.class);
    tokenRepositoryPort = mock(TokenRecuperacionPasswordRepositoryPort.class);
    sessionRepositoryPort = mock(SessionRepositoryPort.class);
    passwordEncoder = mock(PasswordHashPort.class);
    correoPort = mock(RecuperacionPasswordCorreoPort.class);
    auditoria = mock(AuditContextPort.class);

    service =
        new RecuperacionPasswordService(
            userRepositoryPort,
            tokenRepositoryPort,
            sessionRepositoryPort,
            passwordEncoder,
            correoPort,
            auditoria);

    tokensPorHash.clear();
    when(tokenRepositoryPort.save(any())).thenAnswer(inv -> {
      TokenRecuperacionPassword t = inv.getArgument(0);
      if (t.getId() == null) t.setId(1L);
      tokensPorHash.put(t.getTokenHash(), t);
      return t;
    });
    when(tokenRepositoryPort.findByTokenHash(anyString()))
        .thenAnswer(inv -> Optional.ofNullable(tokensPorHash.get(inv.getArgument(0))));
  }

  @Test
  void flujoCompletoSolicitaEnviaCorreoRestableceYRechazaReuso() {
    Usuario usuario = Usuario.builder()
        .id(25L).username("secretaria.ana").email("ana@shuji.edu.pe")
        .usuarioPassword("HASH_OLD").activo(true).debeCambiarPassword(true).build();

    when(userRepositoryPort.findByUsernameOrEmail("ana@shuji.edu.pe")).thenReturn(Optional.of(usuario));
    when(userRepositoryPort.findById(25L)).thenReturn(Optional.of(usuario));
    when(userRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));
    when(passwordEncoder.matches("NuevaClave2026", "HASH_OLD")).thenReturn(false);
    when(passwordEncoder.encode("NuevaClave2026")).thenReturn("HASH_NEW");

    AtomicReference<String> enlaceEnviado = new AtomicReference<>();
    when(correoPort.enviarEnlaceRecuperacion(anyString(), anyString(), anyString(), anyInt()))
        .thenAnswer(inv -> {
          enlaceEnviado.set(inv.getArgument(2));
          return true;
        });

    assertTrue(service.solicitarRecuperacion("ana@shuji.edu.pe"));
    assertNotNull(enlaceEnviado.get());
    String tokenPlano = enlaceEnviado.get().substring(enlaceEnviado.get().indexOf("token=") + 6);
    assertFalse(tokensPorHash.isEmpty());
    // En base se guarda el hash, nunca el token plano
    assertFalse(tokensPorHash.containsKey(tokenPlano));
    assertNotEquals(tokenPlano, tokensPorHash.values().iterator().next().getTokenHash());

    service.restablecerPassword(tokenPlano, "NuevaClave2026");
    assertEquals("HASH_NEW", usuario.getUsuarioPassword());
    assertFalse(Boolean.TRUE.equals(usuario.getDebeCambiarPassword()));
    verify(sessionRepositoryPort).deleteByUsuarioId(25L);

    // Token de un solo uso: segundo intento falla
    assertThrows(
        ReglaNegocioException.class,
        () -> service.restablecerPassword(tokenPlano, "OtraClave2026"));
  }

  @Test
  void rechazaTokenVencido() {
    String tokenPlano = "token-expirado-123";
    // Usamos tokenRepositoryPort con un token vencido simulando su hash
    TokenRecuperacionPassword vencido = TokenRecuperacionPassword.builder()
        .id(2L).usuarioId(25L)
        .tokenHash("irrelevant")
        .fechaExpiracion(LocalDateTime.now().minusMinutes(1))
        .usado(false).build();
    when(tokenRepositoryPort.findByTokenHash(anyString())).thenReturn(Optional.of(vencido));

    assertThrows(
        ReglaNegocioException.class,
        () -> service.restablecerPassword(tokenPlano, "ClaveValida2026"));
    verify(sessionRepositoryPort, never()).deleteByUsuarioId(any());
  }

  @Test
  void correoInexistenteYLimiteIntentosNoRevelanExistencia() {
    when(userRepositoryPort.findByUsernameOrEmail("noexiste@shuji.edu.pe")).thenReturn(Optional.empty());
    assertFalse(service.solicitarRecuperacion("noexiste@shuji.edu.pe"));
    verify(correoPort, never()).enviarEnlaceRecuperacion(anyString(), anyString(), anyString(), anyInt());

    Usuario usuario = Usuario.builder().id(30L).username("u30").email("u30@shuji.edu.pe").activo(true).build();
    when(userRepositoryPort.findByUsernameOrEmail("u30@shuji.edu.pe")).thenReturn(Optional.of(usuario));
    when(tokenRepositoryPort.contarRecientesPorUsuario(any(), any())).thenReturn(5L);

    assertFalse(service.solicitarRecuperacion("u30@shuji.edu.pe"));
    verify(correoPort, never()).enviarEnlaceRecuperacion(anyString(), anyString(), anyString(), anyInt());
  }

  @Test
  void adaptadorCorreoDegradaSinCredencialesYEnviaConDobleSmtp() {
    JavaMailSender mailSender = mock(JavaMailSender.class);
    when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));

    var sinSmtp = new RecuperacionPasswordCorreoAdapter(mailSender, "", "", "");
    assertFalse(sinSmtp.enviarEnlaceRecuperacion("ana@shuji.edu.pe", "ana", "http://localhost/reset?token=x", 30));
    verify(mailSender, never()).send(any(MimeMessage.class));

    var conSmtp = new RecuperacionPasswordCorreoAdapter(mailSender, "user@brevo.com", "secret", "noreply@shuji.edu.pe");
    assertTrue(conSmtp.enviarEnlaceRecuperacion("ana@shuji.edu.pe", "ana", "http://localhost/reset?token=x", 30));
    verify(mailSender).send(any(MimeMessage.class));
  }
}
