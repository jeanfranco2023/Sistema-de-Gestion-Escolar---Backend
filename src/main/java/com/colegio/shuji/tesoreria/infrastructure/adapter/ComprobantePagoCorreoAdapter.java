package com.colegio.shuji.tesoreria.infrastructure.adapter;

import com.colegio.shuji.tesoreria.application.dto.out.ComprobanteMatriculaPdfDto;
import com.colegio.shuji.tesoreria.application.port.out.ComprobantePagoCorreoPort;
import jakarta.mail.internet.MimeMessage;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/**
 * Envía por correo al apoderado el resumen del pago efectuado junto con la boleta PDF adjunta.
 */
@Component
public class ComprobantePagoCorreoAdapter implements ComprobantePagoCorreoPort {

  private static final Logger log = LoggerFactory.getLogger(ComprobantePagoCorreoAdapter.class);
  private static final DateTimeFormatter FECHA_FMT =
      DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.forLanguageTag("es-PE"));

  private final JavaMailSender mailSender;
  private final ComprobanteMatriculaPdfAdapter pdfAdapter;
  private final String fromAddress;
  private final String mailUsername;

  @Autowired
  public ComprobantePagoCorreoAdapter(
      @Autowired(required = false) JavaMailSender mailSender,
      ComprobanteMatriculaPdfAdapter pdfAdapter,
      @Value("${app.mail.from:}") String fromAddress,
      @Value("${spring.mail.username:}") String mailUsername) {
    this.mailSender = mailSender;
    this.pdfAdapter = pdfAdapter;
    this.fromAddress = fromAddress == null ? "" : fromAddress.trim();
    this.mailUsername = mailUsername == null ? "" : mailUsername.trim();
  }

  @Override
  public void enviarComprobantePago(ComprobanteMatriculaPdfDto datos) {
    if (datos == null || datos.emailApoderado() == null || datos.emailApoderado().isBlank()) {
      return;
    }
    if (mailSender == null || mailUsername.isBlank()) {
      log.info(
          "Correo de comprobante {} omitido (SMTP no configurado) para {}",
          datos.numeroComprobante(),
          datos.emailApoderado());
      return;
    }

    byte[] pdfBytes = pdfAdapter.generarComprobantePago(datos);
    CompletableFuture.runAsync(() -> enviarSync(datos, pdfBytes));
  }

  void enviarSync(ComprobanteMatriculaPdfDto datos, byte[] pdfBytes) {
    try {
      MimeMessage mime = mailSender.createMimeMessage();
      MimeMessageHelper helper = new MimeMessageHelper(mime, true, "UTF-8");
      if (!fromAddress.isBlank()) {
        helper.setFrom(fromAddress);
      } else if (!mailUsername.isBlank()) {
        helper.setFrom(mailUsername);
      }
      helper.setTo(datos.emailApoderado().trim());
      String folio = valorSeguro(datos.numeroComprobante());
      helper.setSubject("Comprobante de pago " + folio + " - I.E.P. Shuji Kitamura");
      helper.setText(construirHtml(datos), true);
      helper.addAttachment("Comprobante_" + folio + ".pdf", new ByteArrayResource(pdfBytes));
      mailSender.send(mime);
      log.info("Comprobante {} enviado por correo a {}", folio, datos.emailApoderado());
    } catch (Exception ex) {
      log.warn(
          "No se pudo enviar correo de comprobante {} a {}: {}",
          datos.numeroComprobante(),
          datos.emailApoderado(),
          ex.getMessage());
    }
  }

  private String construirHtml(ComprobanteMatriculaPdfDto d) {
    String fecha = d.fechaEmision() != null
        ? d.fechaEmision().atZoneSameInstant(ZoneId.of("America/Lima")).format(FECHA_FMT)
        : "-";
    String monto = d.montoTotal() != null ? "S/ " + d.montoTotal().setScale(2, java.math.RoundingMode.HALF_UP) : "S/ 0.00";
    String apoderado = HtmlUtils.htmlEscape(valorSeguro(d.nombreApoderado()));
    String estudiante = HtmlUtils.htmlEscape(valorSeguro(d.nombreEstudiante()));
    String dniEst = HtmlUtils.htmlEscape(valorSeguro(d.dniEstudiante()));
    String concepto = HtmlUtils.htmlEscape(valorSeguro(d.concepto()));
    String folio = HtmlUtils.htmlEscape(valorSeguro(d.numeroComprobante()));
    String metodo = HtmlUtils.htmlEscape(valorSeguro(d.metodoPago()));
    String transaccion = HtmlUtils.htmlEscape(valorSeguro(d.transaccionId()));
    String detalleExtra = "";
    if (d.montoMora() != null && d.montoMora().compareTo(BigDecimal.ZERO) > 0) {
      detalleExtra += "<p style='margin:4px 0'><strong>Mora aplicada:</strong> S/ " + d.montoMora() + "</p>";
    }
    if (d.montoDescuento() != null && d.montoDescuento().compareTo(BigDecimal.ZERO) > 0) {
      detalleExtra += "<p style='margin:4px 0'><strong>Descuento pronto pago:</strong> -S/ " + d.montoDescuento() + "</p>";
    }

    return """
        <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;color:#172b4d;border:1px solid #dbe3ed;border-radius:10px;overflow:hidden">
          <div style="background:#14213d;color:#ffffff;padding:20px 24px;border-bottom:4px solid #c6a15b">
            <div style="font-size:11px;letter-spacing:1.4px;color:#e6c684;font-weight:bold">I.E.P. SHUJI KITAMURA</div>
            <h2 style="margin:6px 0 0;font-size:20px">Confirmación y boleta de pago</h2>
          </div>
          <div style="padding:22px 24px;background:#ffffff">
            <p style="margin-top:0">Estimado(a) <strong>%s</strong>,</p>
            <p>Confirmamos el registro de su pago en la tesorería institucional. Adjuntamos su boleta electrónica en formato PDF.</p>
            <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:14px 16px;margin:16px 0;font-size:14px">
              <p style="margin:4px 0"><strong>Comprobante:</strong> %s</p>
              <p style="margin:4px 0"><strong>Estudiante:</strong> %s (DNI %s)</p>
              <p style="margin:4px 0"><strong>Concepto:</strong> %s</p>
              %s
              <p style="margin:4px 0"><strong>Monto total pagado:</strong> %s</p>
              <p style="margin:4px 0"><strong>Método de pago:</strong> %s</p>
              <p style="margin:4px 0"><strong>Referencia:</strong> %s</p>
              <p style="margin:4px 0"><strong>Fecha de emisión (Lima):</strong> %s</p>
            </div>
            <p style="font-size:12px;color:#64748b;margin-bottom:0">
              Este correo fue generado automáticamente por el Sistema de Gestión Escolar I.E.P. Shuji Kitamura.
            </p>
          </div>
        </div>
        """.formatted(apoderado, folio, estudiante, dniEst, concepto, detalleExtra, monto, metodo, transaccion, fecha);
  }

  private String valorSeguro(String value) {
    return value == null || value.isBlank() ? "-" : value.trim();
  }
}
