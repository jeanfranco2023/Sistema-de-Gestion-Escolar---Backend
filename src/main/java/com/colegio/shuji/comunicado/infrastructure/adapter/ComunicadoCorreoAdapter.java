package com.colegio.shuji.comunicado.infrastructure.adapter;

import com.colegio.shuji.comunicado.application.port.out.ComunicadoCorreoPort;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

/**
 * Adaptador SMTP para el envío por lotes de comunicados oficiales a apoderados.
 * Si SMTP no está configurado, degrada de forma segura sin fallar la publicación.
 */
@Component
public class ComunicadoCorreoAdapter implements ComunicadoCorreoPort {

  private static final Logger log = LoggerFactory.getLogger(ComunicadoCorreoAdapter.class);

  private final JavaMailSender mailSender;
  private final String smtpUsername;
  private final String smtpPassword;
  private final String fromAddress;
  private final int loteTamano;

  public ComunicadoCorreoAdapter(
      @Autowired(required = false) JavaMailSender mailSender,
      @Value("${spring.mail.username:}") String smtpUsername,
      @Value("${spring.mail.password:}") String smtpPassword,
      @Value("${app.mail.from:}") String fromAddress,
      @Value("${app.comunicados.correo.lote-tamano:50}") int loteTamano) {
    this.mailSender = mailSender;
    this.smtpUsername = smtpUsername == null ? "" : smtpUsername.trim();
    this.smtpPassword = smtpPassword == null ? "" : smtpPassword.trim();
    this.fromAddress = fromAddress == null ? "" : fromAddress.trim();
    this.loteTamano = Math.max(1, loteTamano);
  }

  @Override
  public ResultadoEnvioLote enviarComunicadoEnLote(
      Long comunicadoId, String titulo, String contenido, List<String> correosDestino) {
    List<String> validos = depurarCorreos(correosDestino);
    if (validos.isEmpty()) {
      return new ResultadoEnvioLote(0, 0, 0, estaSmtpConfigurado());
    }

    if (!estaSmtpConfigurado()) {
      log.warn(
          "SMTP no configurado: se omite envío por correo del comunicado {} ({} destinatarios).",
          comunicadoId,
          validos.size());
      return new ResultadoEnvioLote(validos.size(), 0, 0, false);
    }

    String asunto = "I.E.P. Shuji Kitamura · " + (titulo == null || titulo.isBlank() ? "Comunicado oficial" : titulo.trim());
    String cuerpoTexto =
        "I.E.P. SHUJI KITAMURA - COMUNICADO OFICIAL\n\n"
            + (titulo == null ? "" : titulo.trim())
            + "\n\n"
            + (contenido == null ? "" : contenido.trim())
            + "\n\nPor favor revisa también tu bandeja del portal institucional.";
    String cuerpoHtml = construirHtml(titulo, contenido);

    int enviados = 0;
    int fallidos = 0;

    for (int inicio = 0; inicio < validos.size(); inicio += loteTamano) {
      int fin = Math.min(inicio + loteTamano, validos.size());
      List<String> lote = validos.subList(inicio, fin);
      for (String destino : lote) {
        if (enviarUno(destino, asunto, cuerpoTexto, cuerpoHtml, comunicadoId)) {
          enviados++;
        } else {
          fallidos++;
        }
      }
    }

    log.info(
        "Comunicado {} procesado en lotes de {}: {} destinatarios, {} enviados, {} fallidos.",
        comunicadoId,
        loteTamano,
        validos.size(),
        enviados,
        fallidos);
    return new ResultadoEnvioLote(validos.size(), enviados, fallidos, true);
  }

  private boolean estaSmtpConfigurado() {
    return mailSender != null && !smtpUsername.isBlank() && !smtpPassword.isBlank();
  }

  private List<String> depurarCorreos(List<String> correosDestino) {
    if (correosDestino == null || correosDestino.isEmpty()) {
      return List.of();
    }
    var unicos = new LinkedHashSet<String>();
    for (String c : correosDestino) {
      if (c != null) {
        String limpio = c.trim();
        if (!limpio.isEmpty() && limpio.contains("@")) {
          unicos.add(limpio.toLowerCase(Locale.ROOT));
        }
      }
    }
    return new ArrayList<>(unicos);
  }

  private boolean enviarUno(
      String destino, String asunto, String textoPlano, String html, Long comunicadoId) {
    try {
      MimeMessage mime = mailSender.createMimeMessage();
      if (mime != null) {
        MimeMessageHelper helper = new MimeMessageHelper(mime, true, StandardCharsets.UTF_8.name());
        if (!fromAddress.isBlank()) {
          helper.setFrom(fromAddress);
        }
        helper.setTo(destino);
        helper.setSubject(asunto);
        helper.setText(textoPlano, html);
        mailSender.send(mime);
        return true;
      }
      SimpleMailMessage fallback = new SimpleMailMessage();
      if (!fromAddress.isBlank()) {
        fallback.setFrom(fromAddress);
      }
      fallback.setTo(destino);
      fallback.setSubject(asunto);
      fallback.setText(textoPlano);
      mailSender.send(fallback);
      return true;
    } catch (Exception ex) {
      log.warn(
          "Fallo enviando comunicado {} por correo ({}: {}).",
          comunicadoId,
          ex.getClass().getSimpleName(),
          ex.getMessage());
      return false;
    }
  }

  private String construirHtml(String titulo, String contenido) {
    return """
        <!DOCTYPE html>
        <html lang="es">
        <body style="margin:0;padding:24px;font-family:'Segoe UI',Arial,sans-serif;background:#f8fafc;color:#1e293b;">
          <div style="max-width:600px;margin:0 auto;background:#ffffff;border:1px solid #e2e8f0;border-radius:12px;overflow:hidden;">
            <div style="background:#14213d;color:#ffffff;padding:18px 24px;border-top:4px solid #c49a58;">
              <div style="font-size:12px;letter-spacing:.08em;text-transform:uppercase;color:#fcd34d;font-weight:700;">I.E.P. Shuji Kitamura · Comunicado Oficial</div>
              <h2 style="margin:6px 0 0;font-size:18px;">%s</h2>
            </div>
            <div style="padding:24px;line-height:1.6;white-space:pre-line;font-size:14px;">%s</div>
          </div>
        </body>
        </html>
        """
        .formatted(escapeHtml(titulo == null ? "" : titulo), escapeHtml(contenido == null ? "" : contenido));
  }

  private String escapeHtml(String input) {
    if (input == null) {
      return "";
    }
    return input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;");
  }
}
