package com.colegio.shuji.usuario.infrastructure.adapter;

import com.colegio.shuji.usuario.application.port.out.RecuperacionPasswordCorreoPort;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

@Component
public class RecuperacionPasswordCorreoAdapter implements RecuperacionPasswordCorreoPort {

  private static final Logger log = LoggerFactory.getLogger(RecuperacionPasswordCorreoAdapter.class);

  private final JavaMailSender mailSender;
  private final String smtpUsername;
  private final String smtpPassword;
  private final String fromAddress;

  public RecuperacionPasswordCorreoAdapter(
      @Autowired(required = false) JavaMailSender mailSender,
      @Value("${spring.mail.username:}") String smtpUsername,
      @Value("${spring.mail.password:}") String smtpPassword,
      @Value("${app.mail.from:}") String fromAddress) {
    this.mailSender = mailSender;
    this.smtpUsername = smtpUsername == null ? "" : smtpUsername.trim();
    this.smtpPassword = smtpPassword == null ? "" : smtpPassword.trim();
    this.fromAddress = fromAddress == null ? "" : fromAddress.trim();
  }

  @Override
  public boolean enviarEnlaceRecuperacion(
      String emailDestino,
      String nombreUsuario,
      String enlaceRecuperacion,
      int expiracionMinutos) {
    if (mailSender == null || smtpUsername.isBlank() || smtpPassword.isBlank()) {
      log.warn("SMTP no configurado: no se envió correo de recuperación para {}.", nombreUsuario);
      log.debug("[DEV-ONLY] Enlace de recuperación para {}: {}", nombreUsuario, enlaceRecuperacion);
      return false;
    }

    String asunto = "I.E.P. Shuji Kitamura · Restablecimiento de contraseña";
    String textoPlano =
        "Hola " + (nombreUsuario == null ? "" : nombreUsuario) + ",\n\n"
            + "Recibimos una solicitud para restablecer tu contraseña.\n"
            + "Usa el siguiente enlace (válido por " + expiracionMinutos + " minutos):\n"
            + enlaceRecuperacion + "\n\n"
            + "Si no realizaste esta solicitud, ignora este mensaje.";
    String html =
        """
        <!DOCTYPE html>
        <html lang="es">
        <body style="margin:0;padding:24px;font-family:'Segoe UI',Arial,sans-serif;background:#f8fafc;color:#1e293b;">
          <div style="max-width:560px;margin:0 auto;background:#ffffff;border:1px solid #e2e8f0;border-radius:12px;overflow:hidden;">
            <div style="background:#0F294D;color:#ffffff;padding:18px 24px;">
              <div style="font-size:12px;letter-spacing:.08em;text-transform:uppercase;color:#fcd34d;font-weight:700;">I.E.P. Shuji Kitamura</div>
              <h2 style="margin:6px 0 0;font-size:18px;">Recuperación de cuenta</h2>
            </div>
            <div style="padding:24px;">
              <p>Hola <strong>%s</strong>,</p>
              <p>Haz clic en el siguiente botón para crear una nueva contraseña (válido por %d minutos):</p>
              <p style="margin:20px 0;">
                <a href="%s" style="display:inline-block;background:#0F294D;color:#ffffff;text-decoration:none;padding:11px 20px;border-radius:8px;font-weight:600;">Restablecer contraseña</a>
              </p>
              <p style="font-size:12px;color:#64748b;">Si no solicitaste este cambio, puedes ignorar este correo.</p>
            </div>
          </div>
        </body>
        </html>
        """
            .formatted(
                escapeHtml(nombreUsuario == null ? "" : nombreUsuario),
                expiracionMinutos,
                escapeHtml(enlaceRecuperacion));

    MimeMessage mime = mailSender.createMimeMessage();
    if (mime != null) {
      try {
        MimeMessageHelper helper = new MimeMessageHelper(mime, true, StandardCharsets.UTF_8.name());
        if (!fromAddress.isBlank()) {
          helper.setFrom(fromAddress);
        }
        helper.setTo(emailDestino.trim());
        helper.setSubject(asunto);
        helper.setText(textoPlano, html);
        mailSender.send(mime);
        return true;
      } catch (Exception ex) {
        log.warn("Error enviando correo MIME de recuperación: {}", ex.getMessage());
        return false;
      }
    }

    try {
      SimpleMailMessage fallback = new SimpleMailMessage();
      if (!fromAddress.isBlank()) {
        fallback.setFrom(fromAddress);
      }
      fallback.setTo(emailDestino.trim());
      fallback.setSubject(asunto);
      fallback.setText(textoPlano);
      mailSender.send(fallback);
      return true;
    } catch (Exception ex) {
      log.warn("Error enviando correo fallback de recuperación a {}: {}", emailDestino, ex.getMessage());
      return false;
    }
  }

  private String escapeHtml(String input) {
    return input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;");
  }
}
