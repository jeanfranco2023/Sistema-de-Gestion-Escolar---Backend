package com.colegio.shuji.shared.infrastructure.mail;

import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/**
 * Despachador asíncrono y paralelo de notificaciones por correo institucional (pool dedicado de 6
 * hilos daemon) para garantizar entregas inmediatas sin bloquear hilos HTTP ni la base de datos.
 */
@Slf4j
@Service
public class NotificacionCorreoRapidoService {

  private static final ExecutorService MAIL_POOL =
      Executors.newFixedThreadPool(
          6,
          r -> {
            Thread t = new Thread(r, "shuji-mail-fast");
            t.setDaemon(true);
            return t;
          });

  private final JavaMailSender mailSender;

  @Value("${app.mail.from:}")
  private String fromEmail;

  @Value("${spring.mail.username:}")
  private String smtpUsername;

  @Value("${app.mail.habilitado:true}")
  private boolean mailHabilitado;

  @Autowired
  public NotificacionCorreoRapidoService(@Autowired(required = false) JavaMailSender mailSender) {
    this.mailSender = mailSender;
  }

  public void enviarHtmlAsync(String destinatario, String asunto, String html) {
    if (!puedeEnviar(destinatario)) {
      return;
    }
    CompletableFuture.runAsync(() -> enviarSincrono(destinatario, asunto, html), MAIL_POOL);
  }

  public void enviarLoteParalelo(List<String> destinatarios, String asunto, String html) {
    if (destinatarios == null || destinatarios.isEmpty()) {
      return;
    }
    destinatarios.stream()
        .filter(this::puedeEnviar)
        .distinct()
        .forEach(dest -> CompletableFuture.runAsync(() -> enviarSincrono(dest, asunto, html), MAIL_POOL));
  }

  private boolean puedeEnviar(String destinatario) {
    if (!mailHabilitado || mailSender == null || destinatario == null) {
      return false;
    }
    String limpio = destinatario.trim().toLowerCase(Locale.ROOT);
    return !limpio.isEmpty()
        && limpio.contains("@")
        && !limpio.endsWith(".test")
        && !limpio.endsWith(".invalid");
  }

  private String resolverRemitente() {
    if (fromEmail != null && !fromEmail.isBlank()) {
      return fromEmail.trim();
    }
    if (smtpUsername != null && !smtpUsername.isBlank()) {
      return smtpUsername.trim();
    }
    return "no-reply@shujikitamura.edu.pe";
  }

  private void enviarSincrono(String destinatario, String asunto, String html) {
    try {
      MimeMessage message = mailSender.createMimeMessage();
      MimeMessageHelper helper =
          new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
      helper.setFrom(resolverRemitente());
      helper.setTo(destinatario.trim());
      helper.setSubject(asunto);
      helper.setText(html, true);
      mailSender.send(message);
      log.info("Correo rápido enviado a {} (asunto: {})", destinatario, asunto);
    } catch (Exception ex) {
      log.warn("No se pudo despachar correo rápido a {}: {}", destinatario, ex.getMessage());
    }
  }
}
