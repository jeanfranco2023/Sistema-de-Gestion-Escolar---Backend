package com.colegio.shuji.matricula.infrastructure.adapter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Generador de Constancia Oficial de Matrícula en formato PDF utilizando Apache PDFBox 3.x.
 */
@Component
public class ConstanciaMatriculaPdfAdapter {

  private static final Logger log = LoggerFactory.getLogger(ConstanciaMatriculaPdfAdapter.class);
  private static final DateTimeFormatter FECHA_FMT =
      DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.forLanguageTag("es-PE"));

  public record DatosConstanciaMatricula(
      Long matriculaId,
      String codigoMatricula,
      Integer anioLectivo,
      String estadoMatricula,
      OffsetDateTime fechaMatricula,
      String modalidadIngreso,
      String nombreEstudiante,
      String dniEstudiante,
      String codigoEstudiante,
      String nivelNombre,
      String gradoNombre,
      String seccionLetra,
      String nombreApoderado,
      String dniApoderado) {}

  public byte[] generarPdf(DatosConstanciaMatricula datos) {
    try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      PDPage page = new PDPage(PDRectangle.A4);
      doc.addPage(page);

      PDType1Font fontBold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
      PDType1Font fontRegular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
      PDType1Font fontOblique = new PDType1Font(Standard14Fonts.FontName.HELVETICA_OBLIQUE);

      try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
        float pageWidth = page.getMediaBox().getWidth();
        float pageHeight = page.getMediaBox().getHeight();

        cs.setNonStrokingColor(20 / 255f, 33 / 255f, 61 / 255f);
        cs.addRect(0, pageHeight - 85, pageWidth, 85);
        cs.fill();

        cs.setNonStrokingColor(196 / 255f, 154 / 255f, 88 / 255f);
        cs.addRect(0, pageHeight - 90, pageWidth, 5);
        cs.fill();

        dibujarTexto(cs, fontBold, 18, 40, pageHeight - 40, "I.E.P. SHUJI KITAMURA", 1f, 1f, 1f);
        dibujarTexto(
            cs,
            fontRegular,
            9,
            40,
            pageHeight - 55,
            "GESTIÓN ACADÉMICA  /  CONSTANCIA DE MATRÍCULA",
            0.85f,
            0.85f,
            0.85f);

        float y = pageHeight - 125;
        dibujarTexto(
            cs,
            fontBold,
            15,
            40,
            y,
            "CONSTANCIA OFICIAL DE MATRÍCULA ESCOLAR",
            20 / 255f,
            33 / 255f,
            61 / 255f);
        y -= 18;
        String fechaEmision =
            OffsetDateTime.now(ZoneId.of("America/Lima")).format(FECHA_FMT);
        dibujarTexto(
            cs,
            fontRegular,
            9,
            40,
            y,
            "Emitido (Lima): " + fechaEmision + "   |   Código: " + valorSeguro(datos.codigoMatricula()),
            100 / 255f,
            116 / 255f,
            139 / 255f);
        y -= 30;

        dibujarHeader(cs, fontBold, 40, y, pageWidth - 80, 20, "1. DATOS DEL ESTUDIANTE");
        y -= 24;
        dibujarBox(cs, 40, y - 54, pageWidth - 80, 54);
        dibujarDato(cs, fontBold, fontRegular, 50, y - 16, "Estudiante:", datos.nombreEstudiante());
        dibujarDato(cs, fontBold, fontRegular, 360, y - 16, "DNI:", datos.dniEstudiante());
        dibujarDato(cs, fontBold, fontRegular, 50, y - 34, "Código interno:", datos.codigoEstudiante());
        dibujarDato(cs, fontBold, fontRegular, 360, y - 34, "Modalidad:", datos.modalidadIngreso());
        y -= 72;

        dibujarHeader(cs, fontBold, 40, y, pageWidth - 80, 20, "2. DATOS ACADÉMICOS DE MATRÍCULA");
        y -= 24;
        dibujarBox(cs, 40, y - 70, pageWidth - 80, 70);
        dibujarDato(
            cs,
            fontBold,
            fontRegular,
            50,
            y - 16,
            "Año lectivo:",
            datos.anioLectivo() != null ? String.valueOf(datos.anioLectivo()) : "-");
        dibujarDato(cs, fontBold, fontRegular, 360, y - 16, "Estado:", datos.estadoMatricula());
        dibujarDato(cs, fontBold, fontRegular, 50, y - 34, "Nivel:", datos.nivelNombre());
        dibujarDato(cs, fontBold, fontRegular, 360, y - 34, "Grado / Sección:",
            valorSeguro(datos.gradoNombre()) + " - " + valorSeguro(datos.seccionLetra()));
        String fechaMat =
            datos.fechaMatricula() != null
                ? datos.fechaMatricula().atZoneSameInstant(ZoneId.of("America/Lima")).format(FECHA_FMT)
                : "-";
        dibujarDato(cs, fontBold, fontRegular, 50, y - 52, "Fecha registro:", fechaMat);
        y -= 88;

        dibujarHeader(cs, fontBold, 40, y, pageWidth - 80, 20, "3. APODERADO RESPONSABLE");
        y -= 24;
        dibujarBox(cs, 40, y - 40, pageWidth - 80, 40);
        dibujarDato(cs, fontBold, fontRegular, 50, y - 16, "Apoderado(a):", datos.nombreApoderado());
        dibujarDato(cs, fontBold, fontRegular, 360, y - 16, "DNI:", datos.dniApoderado());

        cs.setStrokingColor(226 / 255f, 232 / 255f, 240 / 255f);
        cs.setLineWidth(1f);
        cs.moveTo(40, 50);
        cs.lineTo(pageWidth - 40, 50);
        cs.stroke();

        String pie = "Documento oficial generado por el Sistema Escolar I.E.P. Shuji Kitamura";
        float width = calcularAncho(fontOblique, 8f, pie);
        dibujarTexto(
            cs,
            fontOblique,
            8f,
            (pageWidth - width) / 2f,
            36,
            pie,
            148 / 255f,
            163 / 255f,
            184 / 255f);
      }

      doc.save(out);
      return out.toByteArray();
    } catch (IOException ex) {
      log.error("Error generando PDF de constancia de matrícula", ex);
      throw new IllegalStateException("No se pudo generar la constancia de matrícula PDF", ex);
    }
  }

  private void dibujarHeader(
      PDPageContentStream cs, PDType1Font font, float x, float y, float w, float h, String titulo)
      throws IOException {
    cs.setNonStrokingColor(20 / 255f, 33 / 255f, 61 / 255f);
    cs.addRect(x, y, w, h);
    cs.fill();
    dibujarTexto(cs, font, 9, x + 8, y + 6, titulo, 1f, 1f, 1f);
  }

  private void dibujarBox(PDPageContentStream cs, float x, float y, float w, float h)
      throws IOException {
    cs.setNonStrokingColor(250 / 255f, 250 / 255f, 250 / 255f);
    cs.addRect(x, y, w, h);
    cs.fill();
    cs.setStrokingColor(226 / 255f, 232 / 255f, 240 / 255f);
    cs.setLineWidth(1f);
    cs.addRect(x, y, w, h);
    cs.stroke();
  }

  private void dibujarDato(
      PDPageContentStream cs,
      PDType1Font fontBold,
      PDType1Font fontRegular,
      float x,
      float y,
      String label,
      String valor)
      throws IOException {
    dibujarTexto(cs, fontBold, 8.5f, x, y, label, 100 / 255f, 116 / 255f, 139 / 255f);
    float labelWidth = calcularAncho(fontBold, 8.5f, label) + 6;
    dibujarTexto(cs, fontRegular, 8.5f, x + labelWidth, y, valorSeguro(valor), 30 / 255f, 41 / 255f, 59 / 255f);
  }

  private void dibujarTexto(
      PDPageContentStream cs,
      PDType1Font font,
      float size,
      float x,
      float y,
      String text,
      float r,
      float g,
      float b)
      throws IOException {
    cs.beginText();
    cs.setFont(font, size);
    cs.setNonStrokingColor(r, g, b);
    cs.newLineAtOffset(x, y);
    cs.showText(sanitizar(text));
    cs.endText();
  }

  private float calcularAncho(PDType1Font font, float size, String text) {
    try {
      return font.getStringWidth(sanitizar(text)) * size / 1000f;
    } catch (Exception e) {
      return text.length() * size * 0.5f;
    }
  }

  private String valorSeguro(String value) {
    return value == null || value.isBlank() ? "-" : value;
  }

  private String sanitizar(String text) {
    if (text == null) return "";
    return text.replaceAll("[^\\x20-\\x7E\\xA0-\\xFF]", " ").trim();
  }
}
