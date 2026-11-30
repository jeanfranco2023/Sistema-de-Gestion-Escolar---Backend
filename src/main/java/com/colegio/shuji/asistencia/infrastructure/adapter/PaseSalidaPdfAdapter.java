package com.colegio.shuji.asistencia.infrastructure.adapter;

import com.colegio.shuji.asistencia.application.dto.out.SalidaEstudianteResponseDto;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Component;

@Component
public class PaseSalidaPdfAdapter {

  private static final Color AZUL = new Color(20, 33, 61);
  private static final Color DORADO = new Color(198, 161, 91);
  private static final DateTimeFormatter FMT =
      DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.of("America/Lima"));

  public byte[] generarPasePdf(SalidaEstudianteResponseDto salida) {
    try (PDDocument doc = new PDDocument();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      PDPage page = new PDPage(PDRectangle.A5);
      doc.addPage(page);

      PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
      PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

      try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
        float w = page.getMediaBox().getWidth();
        float h = page.getMediaBox().getHeight();

        cs.setNonStrokingColor(AZUL);
        cs.addRect(0, h - 75, w, 75);
        cs.fill();
        cs.setNonStrokingColor(DORADO);
        cs.addRect(0, h - 79, w, 4);
        cs.fill();

        cs.beginText();
        cs.setFont(bold, 13);
        cs.setNonStrokingColor(Color.WHITE);
        cs.newLineAtOffset(28, h - 34);
        cs.showText("I.E.P. SHUJI KITAMURA");
        cs.endText();

        cs.beginText();
        cs.setFont(regular, 10);
        cs.setNonStrokingColor(new Color(220, 232, 247));
        cs.newLineAtOffset(28, h - 52);
        cs.showText("PASE OFICIAL DE SALIDA ESCOLAR #" + salida.id());
        cs.endText();

        float y = h - 110;
        String fechaTxt = salida.fechaHoraSalida() != null ? FMT.format(salida.fechaHoraSalida()) : "-";
        String[][] campos = {
          {"Tipo de salida:", salida.tipoSalida()},
          {"Fecha y hora:", fechaTxt},
          {"Estudiante:", salida.estudianteNombre()},
          {"DNI / Seccion:", (salida.estudianteDni() != null ? salida.estudianteDni() : "-") + " / " + salida.seccionLabel()},
          {"Retirado por:", salida.personaRetiraNombre()},
          {"DNI / Parentesco:", (salida.personaRetiraDni() != null ? salida.personaRetiraDni() : "-") + " / " + (salida.parentesco() != null ? salida.parentesco() : "-")},
          {"Motivo:", salida.motivo()},
          {"Autorizado por:", salida.registradoPorNombre()}
        };

        for (String[] campo : campos) {
          cs.beginText();
          cs.setFont(bold, 9.5f);
          cs.setNonStrokingColor(AZUL);
          cs.newLineAtOffset(28, y);
          cs.showText(limpiar(campo[0]));
          cs.endText();

          cs.beginText();
          cs.setFont(regular, 9.5f);
          cs.setNonStrokingColor(Color.DARK_GRAY);
          cs.newLineAtOffset(145, y);
          cs.showText(limpiar(recortar(campo[1], 46)));
          cs.endText();
          y -= 24;
        }

        cs.setStrokingColor(Color.GRAY);
        cs.moveTo(45, 75);
        cs.lineTo(185, 75);
        cs.moveTo(235, 75);
        cs.lineTo(375, 75);
        cs.stroke();

        cs.beginText();
        cs.setFont(regular, 8.5f);
        cs.setNonStrokingColor(Color.GRAY);
        cs.newLineAtOffset(65, 62);
        cs.showText("Firma quien retira");
        cs.newLineAtOffset(195, 0);
        cs.showText("Auxiliar / Porteria");
        cs.endText();
      }

      doc.save(out);
      return out.toByteArray();
    } catch (IOException ex) {
      throw new IllegalStateException("No se pudo generar el pase de salida PDF", ex);
    }
  }

  private String recortar(String texto, int max) {
    if (texto == null) return "-";
    String t = texto.trim();
    return t.length() <= max ? t : t.substring(0, max - 1) + ".";
  }

  private String limpiar(String s) {
    if (s == null) return "";
    return s.replace('ñ', 'n').replace('Ñ', 'N')
        .replace('á', 'a').replace('é', 'e').replace('í', 'i').replace('ó', 'o').replace('ú', 'u')
        .replace('Á', 'A').replace('É', 'E').replace('Í', 'I').replace('Ó', 'O').replace('Ú', 'U')
        .replaceAll("[^\\x20-\\x7E]", " ");
  }
}
