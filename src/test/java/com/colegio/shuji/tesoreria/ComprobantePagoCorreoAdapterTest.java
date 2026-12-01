package com.colegio.shuji.tesoreria;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.colegio.shuji.tesoreria.application.dto.out.ComprobanteMatriculaPdfDto;
import com.colegio.shuji.tesoreria.infrastructure.adapter.ComprobanteMatriculaPdfAdapter;
import com.colegio.shuji.tesoreria.infrastructure.adapter.ComprobantePagoCorreoAdapter;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;

class ComprobantePagoCorreoAdapterTest {

  private final ComprobanteMatriculaPdfAdapter pdfAdapter = new ComprobanteMatriculaPdfAdapter();

  private ComprobanteMatriculaPdfDto sampleDto(String email) {
    return new ComprobanteMatriculaPdfDto(
        "B001-00000123",
        "BOLETA",
        OffsetDateTime.now(),
        "MERCADO_PAGO",
        "MP-998877",
        "Rosa Salazar Mendoza",
        "41234567",
        email,
        "987654321",
        "Av. Los Alamos 450",
        "Camila Quispe Salazar",
        "76543210",
        "Primaria 4° - A",
        "MAT-000042",
        new BigDecimal("350.00"),
        "Pensión Marzo 2026");
  }

  @Test
  void degradaDeFormaSeguraSinSmtpOSinCorreo() {
    var sinSmtp = new ComprobantePagoCorreoAdapter(null, pdfAdapter, "", "");
    assertDoesNotThrow(() -> sinSmtp.enviarComprobantePago(sampleDto("rosa@example.com")));

    var mailSender = mock(JavaMailSender.class);
    var sinUsuario = new ComprobantePagoCorreoAdapter(mailSender, pdfAdapter, "", "");
    assertDoesNotThrow(() -> sinUsuario.enviarComprobantePago(sampleDto("rosa@example.com")));

    var sinEmail = new ComprobantePagoCorreoAdapter(mailSender, pdfAdapter, "noreply@shuji.edu.pe", "user");
    assertDoesNotThrow(() -> sinEmail.enviarComprobantePago(sampleDto("")));
  }

  @Test
  void armaYEnviaCorreoConBoletaPdfAdjunta() throws Exception {
    var mailSender = mock(JavaMailSender.class);
    var mime = new MimeMessage(Session.getInstance(new Properties()));
    when(mailSender.createMimeMessage()).thenReturn(mime);

    var adapter = new ComprobantePagoCorreoAdapter(mailSender, pdfAdapter, "tesoreria@shuji.edu.pe", "smtp-user");
    var dto = sampleDto("rosa@example.com");
    byte[] pdf = pdfAdapter.generarComprobantePago(dto);

    // Invocar envío directo del mensaje para verificar contenido y adjunto sin depender del hilo async
    var method = ComprobantePagoCorreoAdapter.class.getDeclaredMethod(
        "enviarSync", ComprobanteMatriculaPdfDto.class, byte[].class);
    method.setAccessible(true);
    method.invoke(adapter, dto, pdf);

    verify(mailSender).send(mime);
    assertTrue(mime.getSubject().contains("B001-00000123"));
    assertEquals("rosa@example.com", mime.getAllRecipients()[0].toString());
    assertTrue(mime.getContent() instanceof MimeMultipart);
  }
}
