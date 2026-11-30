package com.colegio.shuji.matricula.infrastructure.adapter;

import com.colegio.shuji.matricula.application.dto.out.ApoderadoFichaResponseDto;
import com.colegio.shuji.matricula.application.dto.out.EstadoPagoMatriculaFicha;
import com.colegio.shuji.matricula.application.dto.out.FichaMatriculaResponseDto;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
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
 * Generador nativo en PDF (Apache PDFBox 3.x) para la Ficha Completa de Matrícula.
 */
@Component
public class FichaMatriculaPdfAdapter {

  private static final Logger log = LoggerFactory.getLogger(FichaMatriculaPdfAdapter.class);
  private static final DateTimeFormatter FECHA_HORA_FMT =
      DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.forLanguageTag("es-PE"));
  private static final DateTimeFormatter FECHA_FMT =
      DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("es-PE"));
  private static final float MARGIN_X = 40f;
  private static final float FOOTER_Y = 48f;

  public record DatosAcademicosFicha(
      Integer anioLectivo,
      String nivelNombre,
      String gradoNombre,
      String seccionLetra,
      String codigoAula) {}

  public byte[] generarPdf(FichaMatriculaResponseDto ficha, DatosAcademicosFicha academicos) {
    if (ficha == null || ficha.matricula() == null || ficha.estudiante() == null) {
      throw new IllegalArgumentException("La ficha de matrícula es obligatoria para generar el PDF");
    }

    try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      PDType1Font fontBold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
      PDType1Font fontRegular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
      PDType1Font fontOblique = new PDType1Font(Standard14Fonts.FontName.HELVETICA_OBLIQUE);
      PDType1Font fontMono = new PDType1Font(Standard14Fonts.FontName.COURIER_BOLD);

      PDPage page = new PDPage(PDRectangle.A4);
      doc.addPage(page);
      float pageWidth = page.getMediaBox().getWidth();
      float pageHeight = page.getMediaBox().getHeight();
      float contentWidth = pageWidth - (MARGIN_X * 2f);

      PDPageContentStream cs = new PDPageContentStream(doc, page);
      try {
        dibujarCabeceraPrincipal(cs, fontBold, fontRegular, fontMono, pageWidth, pageHeight, ficha);
        float y = pageHeight - 118f;

        // Estado + Fecha de emisión
        String estadoTxt = etiquetaEstado(ficha.matricula().estadoMatricula() != null
            ? ficha.matricula().estadoMatricula().name() : "-");
        dibujarPill(cs, fontBold, MARGIN_X, y, estadoTxt);
        String fechaEmision = OffsetDateTime.now(ZoneId.of("America/Lima")).format(FECHA_HORA_FMT);
        dibujarTexto(cs, fontRegular, 8.5f, pageWidth - MARGIN_X - 165f, y + 5f,
            "Emitido (Lima): " + fechaEmision, 100 / 255f, 116 / 255f, 139 / 255f);
        y -= 24f;

        // Sección 1: Identificación del estudiante
        var est = ficha.estudiante();
        dibujarHeaderSeccion(cs, fontBold, MARGIN_X, y, contentWidth, 20f,
            "1. IDENTIFICACIÓN DEL ESTUDIANTE");
        y -= 4f;
        float hEst = 84f;
        dibujarCaja(cs, MARGIN_X, y - hEst, contentWidth, hEst);

        String nombreCompletoEst = concatenar(est.apellidoPaterno(), est.apellidoMaterno(), est.nombres(), true);
        dibujarDato(cs, fontBold, fontRegular, MARGIN_X + 10f, y - 16f, "Apellidos y nombres:", nombreCompletoEst);
        String docEst = (est.tipoDocumento() != null ? est.tipoDocumento().name() : "DNI")
            + " " + valorSeguro(est.numeroDocumento());
        dibujarDato(cs, fontBold, fontRegular, MARGIN_X + 10f, y - 34f, "Documento:", docEst);
        dibujarDato(cs, fontBold, fontRegular, 330f, y - 34f, "Fecha nacimiento:",
            est.fechaNacimiento() != null ? est.fechaNacimiento().format(FECHA_FMT) : "-");
        String generoTxt = est.genero() == null ? "No registrado"
            : ("F".equalsIgnoreCase(est.genero().name()) ? "Femenino" : "Masculino");
        dibujarDato(cs, fontBold, fontRegular, MARGIN_X + 10f, y - 52f, "Género:", generoTxt);
        String codEst = est.codigoEstudianteSiagie() != null && !est.codigoEstudianteSiagie().isBlank()
            ? est.codigoEstudianteSiagie()
            : valorSeguro(est.codigoInterno());
        dibujarDato(cs, fontBold, fontRegular, 330f, y - 52f, "Código estudiante:", codEst);
        dibujarDato(cs, fontBold, fontRegular, MARGIN_X + 10f, y - 70f, "Validación RENIEC:",
            Boolean.TRUE.equals(est.validadoReniec()) ? "Validado" : "Pendiente");
        dibujarDato(cs, fontBold, fontRegular, 330f, y - 70f, "Grupo sanguíneo:",
            valorSeguro(est.grupoSanguineo()));
        y -= (hEst + 18f);

        // Sección 2: Datos de matrícula
        var mat = ficha.matricula();
        String obs = valorSeguro(mat.observaciones());
        List<String> lineasObs = dividirLineas(fontRegular, 8.5f, obs, contentWidth - 110f);
        if (lineasObs.isEmpty()) lineasObs = List.of("-");
        float hMat = 76f + (lineasObs.size() - 1) * 12f;

        dibujarHeaderSeccion(cs, fontBold, MARGIN_X, y, contentWidth, 20f,
            "2. DATOS DE MATRÍCULA");
        y -= 4f;
        dibujarCaja(cs, MARGIN_X, y - hMat, contentWidth, hMat);

        String anioTxt = academicos != null && academicos.anioLectivo() != null
            ? String.valueOf(academicos.anioLectivo())
            : (mat.anioLectivoId() != null ? String.valueOf(mat.anioLectivoId()) : "-");
        String gradoSeccion = academicos != null
            ? concatenarGradoSeccion(academicos.nivelNombre(), academicos.gradoNombre(), academicos.seccionLetra())
            : ("Sección #" + valorSeguro(mat.seccionId()));
        String aulaTxt = academicos != null && academicos.codigoAula() != null && !academicos.codigoAula().isBlank()
            ? academicos.codigoAula()
            : "Por asignar";
        String fechaMat = mat.fechaMatricula() != null
            ? mat.fechaMatricula().atZoneSameInstant(ZoneId.of("America/Lima")).format(FECHA_HORA_FMT)
            : "-";
        EstadoPagoMatriculaFicha estadoPago = ficha.estadoPagoMatricula() != null
            ? ficha.estadoPagoMatricula()
            : mat.estadoPagoMatricula();

        dibujarDato(cs, fontBold, fontRegular, MARGIN_X + 10f, y - 16f, "Año lectivo:", anioTxt);
        dibujarDato(cs, fontBold, fontRegular, 330f, y - 16f, "Fecha registro:", fechaMat);
        dibujarDato(cs, fontBold, fontRegular, MARGIN_X + 10f, y - 34f, "Grado / Sección:", gradoSeccion);
        dibujarDato(cs, fontBold, fontRegular, 330f, y - 34f, "Aula:", aulaTxt);
        dibujarDato(cs, fontBold, fontRegular, MARGIN_X + 10f, y - 52f, "Pago matrícula:",
            etiquetaEstadoPago(estadoPago));
        dibujarDato(cs, fontBold, fontRegular, 330f, y - 52f, "Modalidad:",
            mat.modalidadIngreso() != null ? mat.modalidadIngreso().name() : "REGULAR");

        dibujarTexto(cs, fontBold, 8.5f, MARGIN_X + 10f, y - 68f, "Observaciones:",
            100 / 255f, 116 / 255f, 139 / 255f);
        float obsY = y - 68f;
        for (String linea : lineasObs) {
          dibujarTexto(cs, fontRegular, 8.5f, MARGIN_X + 86f, obsY, linea,
              30 / 255f, 41 / 255f, 59 / 255f);
          obsY -= 12f;
        }
        y -= (hMat + 18f);

        // Sección 3: Apoderados registrados
        List<ApoderadoFichaResponseDto> listaApoderados = ficha.apoderados() != null ? ficha.apoderados() : List.of();
        if (listaApoderados.isEmpty()) {
          if (y < FOOTER_Y + 90f) {
            dibujarPiePagina(cs, fontOblique, pageWidth);
            cs.close();
            page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            cs = new PDPageContentStream(doc, page);
            y = pageHeight - 50f;
          }
          dibujarHeaderSeccion(cs, fontBold, MARGIN_X, y, contentWidth, 20f, "3. APODERADOS REGISTRADOS");
          y -= 4f;
          dibujarCaja(cs, MARGIN_X, y - 34f, contentWidth, 34f);
          dibujarTexto(cs, fontRegular, 8.5f, MARGIN_X + 10f, y - 20f,
              "No hay apoderados asociados en el registro.", 71 / 255f, 85 / 255f, 105 / 255f);
          y -= 52f;
        } else {
          for (int i = 0; i < listaApoderados.size(); i++) {
            var vinculo = listaApoderados.get(i);
            var apo = vinculo.apoderado();
            String direccionTxt = apo != null ? valorSeguro(apo.direccion()) : "-";
            List<String> lineasDir = dividirLineas(fontRegular, 8.5f, direccionTxt, contentWidth - 85f);
            if (lineasDir.isEmpty()) lineasDir = List.of("-");
            float hApo = 88f + (lineasDir.size() - 1) * 12f;

            if (y - (24f + hApo + 20f) < FOOTER_Y + 60f) {
              dibujarPiePagina(cs, fontOblique, pageWidth);
              cs.close();
              page = new PDPage(PDRectangle.A4);
              doc.addPage(page);
              cs = new PDPageContentStream(doc, page);
              y = pageHeight - 50f;
            }

            String tituloApo = listaApoderados.size() == 1
                ? "3. APODERADO REGISTRADO"
                : "3." + (i + 1) + " APODERADO REGISTRADO";
            dibujarHeaderSeccion(cs, fontBold, MARGIN_X, y, contentWidth, 20f, tituloApo);
            y -= 4f;
            dibujarCaja(cs, MARGIN_X, y - hApo, contentWidth, hApo);

            String nombreApo = apo == null ? "-" : concatenar(
                apo.apellidoPaterno(), apo.apellidoMaterno(), apo.nombres(), true);
            String docApo = apo == null ? "-"
                : (apo.tipoDocumento() != null ? apo.tipoDocumento().name() : "DNI")
                    + " " + valorSeguro(apo.numeroDocumento());
            dibujarDato(cs, fontBold, fontRegular, MARGIN_X + 10f, y - 16f, "Apellidos y nombres:", nombreApo);
            dibujarDato(cs, fontBold, fontRegular, MARGIN_X + 10f, y - 34f, "Documento:", docApo);
            dibujarDato(cs, fontBold, fontRegular, 330f, y - 34f, "Parentesco:",
                vinculo.parentesco() != null ? vinculo.parentesco().name() : "-");
            dibujarDato(cs, fontBold, fontRegular, MARGIN_X + 10f, y - 52f, "Celular:",
                apo != null ? valorSeguro(apo.celular()) : "-");
            dibujarDato(cs, fontBold, fontRegular, 330f, y - 52f, "Resp. económica:",
                Boolean.TRUE.equals(vinculo.esResponsableEconomico()) ? "Responsable de pago" : "No responsable");
            dibujarDato(cs, fontBold, fontRegular, MARGIN_X + 10f, y - 70f, "Correo:",
                apo != null ? valorSeguro(apo.email()) : "-");

            dibujarTexto(cs, fontBold, 8.5f, MARGIN_X + 10f, y - 84f, "Dirección:",
                100 / 255f, 116 / 255f, 139 / 255f);
            float dirY = y - 84f;
            for (String linea : lineasDir) {
              dibujarTexto(cs, fontRegular, 8.5f, MARGIN_X + 64f, dirY, linea,
                  30 / 255f, 41 / 255f, 59 / 255f);
              dirY -= 12f;
            }
            y -= (hApo + 16f);
          }
        }

        // Bloque de firmas
        if (y < FOOTER_Y + 75f) {
          dibujarPiePagina(cs, fontOblique, pageWidth);
          cs.close();
          page = new PDPage(PDRectangle.A4);
          doc.addPage(page);
          cs = new PDPageContentStream(doc, page);
          y = pageHeight - 70f;
        }
        float firmaY = Math.max(FOOTER_Y + 46f, y - 42f);
        cs.setStrokingColor(113 / 255f, 128 / 255f, 150 / 255f);
        cs.setLineWidth(0.9f);
        cs.moveTo(MARGIN_X + 20f, firmaY);
        cs.lineTo(MARGIN_X + 210f, firmaY);
        cs.moveTo(pageWidth - MARGIN_X - 210f, firmaY);
        cs.lineTo(pageWidth - MARGIN_X - 20f, firmaY);
        cs.stroke();

        dibujarTextoCentrado(cs, fontRegular, 9f, MARGIN_X + 20f, 190f, firmaY - 13f,
            "Firma del apoderado", 71 / 255f, 85 / 255f, 105 / 255f);
        dibujarTextoCentrado(cs, fontRegular, 9f, pageWidth - MARGIN_X - 210f, 190f, firmaY - 13f,
            "Secretaría académica", 71 / 255f, 85 / 255f, 105 / 255f);

        dibujarPiePagina(cs, fontOblique, pageWidth);
      } finally {
        cs.close();
      }

      doc.save(out);
      return out.toByteArray();
    } catch (IOException ex) {
      log.error("Error generando PDF de ficha de matrícula", ex);
      throw new IllegalStateException("No se pudo generar la ficha de matrícula en PDF", ex);
    }
  }

  private void dibujarCabeceraPrincipal(
      PDPageContentStream cs,
      PDType1Font fontBold,
      PDType1Font fontRegular,
      PDType1Font fontMono,
      float pageWidth,
      float pageHeight,
      FichaMatriculaResponseDto ficha) throws IOException {
    cs.setNonStrokingColor(20 / 255f, 33 / 255f, 61 / 255f);
    cs.addRect(0, pageHeight - 86f, pageWidth, 86f);
    cs.fill();

    cs.setNonStrokingColor(198 / 255f, 161 / 255f, 91 / 255f);
    cs.addRect(0, pageHeight - 91f, pageWidth, 5f);
    cs.fill();

    dibujarTexto(cs, fontBold, 10f, MARGIN_X, pageHeight - 28f,
        "I.E.P. SHUJI KITAMURA", 230 / 255f, 198 / 255f, 132 / 255f);
    dibujarTexto(cs, fontBold, 18f, MARGIN_X, pageHeight - 50f,
        "FICHA DE MATRÍCULA", 1f, 1f, 1f);
    dibujarTexto(cs, fontRegular, 9f, MARGIN_X, pageHeight - 67f,
        "Registro académico integral del estudiante", 203 / 255f, 213 / 255f, 225 / 255f);

    String codigo = "MAT-" + String.format("%06d", ficha.matricula().id());
    dibujarTexto(cs, fontRegular, 8.5f, pageWidth - MARGIN_X - 110f, pageHeight - 34f,
        "Código de matrícula", 203 / 255f, 213 / 255f, 225 / 255f);
    dibujarTexto(cs, fontMono, 13.5f, pageWidth - MARGIN_X - 110f, pageHeight - 54f,
        codigo, 1f, 1f, 1f);
  }

  private void dibujarPill(PDPageContentStream cs, PDType1Font fontBold, float x, float y, String texto)
      throws IOException {
    String clean = sanitizar(texto);
    float w = Math.max(90f, calcularAncho(fontBold, 8.5f, clean) + 22f);
    cs.setNonStrokingColor(241 / 255f, 245 / 255f, 249 / 255f);
    cs.addRect(x, y, w, 18f);
    cs.fill();
    cs.setStrokingColor(203 / 255f, 213 / 255f, 225 / 255f);
    cs.setLineWidth(0.8f);
    cs.addRect(x, y, w, 18f);
    cs.stroke();
    dibujarTexto(cs, fontBold, 8.5f, x + 11f, y + 5.5f, clean, 20 / 255f, 33 / 255f, 61 / 255f);
  }

  private void dibujarHeaderSeccion(
      PDPageContentStream cs, PDType1Font font, float x, float y, float w, float h, String titulo)
      throws IOException {
    cs.setNonStrokingColor(20 / 255f, 33 / 255f, 61 / 255f);
    cs.addRect(x, y, w, h);
    cs.fill();
    cs.setNonStrokingColor(198 / 255f, 161 / 255f, 91 / 255f);
    cs.addRect(x, y, 4f, h);
    cs.fill();
    dibujarTexto(cs, font, 9f, x + 10f, y + 6.5f, titulo, 1f, 1f, 1f);
  }

  private void dibujarCaja(PDPageContentStream cs, float x, float y, float w, float h)
      throws IOException {
    cs.setNonStrokingColor(250 / 255f, 251 / 255f, 253 / 255f);
    cs.addRect(x, y, w, h);
    cs.fill();
    cs.setStrokingColor(219 / 255f, 227 / 255f, 237 / 255f);
    cs.setLineWidth(0.9f);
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
      String valor) throws IOException {
    dibujarTexto(cs, fontBold, 8.5f, x, y, label, 100 / 255f, 116 / 255f, 139 / 255f);
    float labelWidth = calcularAncho(fontBold, 8.5f, label) + 5f;
    dibujarTexto(cs, fontRegular, 8.5f, x + labelWidth, y, valorSeguro(valor),
        23 / 255f, 43 / 255f, 77 / 255f);
  }

  private void dibujarPiePagina(PDPageContentStream cs, PDType1Font fontOblique, float pageWidth)
      throws IOException {
    cs.setStrokingColor(219 / 255f, 227 / 255f, 237 / 255f);
    cs.setLineWidth(0.8f);
    cs.moveTo(MARGIN_X, 38f);
    cs.lineTo(pageWidth - MARGIN_X, 38f);
    cs.stroke();
    String pie = "Documento informativo generado desde el registro institucional I.E.P. Shuji Kitamura.";
    float w = calcularAncho(fontOblique, 8f, pie);
    dibujarTexto(cs, fontOblique, 8f, (pageWidth - w) / 2f, 25f, pie,
        148 / 255f, 163 / 255f, 184 / 255f);
  }

  private void dibujarTextoCentrado(
      PDPageContentStream cs,
      PDType1Font font,
      float size,
      float x,
      float boxWidth,
      float y,
      String text,
      float r,
      float g,
      float b) throws IOException {
    float tw = calcularAncho(font, size, text);
    dibujarTexto(cs, font, size, x + Math.max(0f, (boxWidth - tw) / 2f), y, text, r, g, b);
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
      float b) throws IOException {
    cs.beginText();
    cs.setFont(font, size);
    cs.setNonStrokingColor(r, g, b);
    cs.newLineAtOffset(x, y);
    cs.showText(sanitizar(text));
    cs.endText();
  }

  private List<String> dividirLineas(PDType1Font font, float size, String text, float maxWidth) {
    String limpio = sanitizar(text);
    if (limpio.isEmpty()) return List.of("-");
    List<String> lineas = new ArrayList<>();
    StringBuilder actual = new StringBuilder();
    for (String palabra : limpio.split("\\s+")) {
      String candidato = actual.isEmpty() ? palabra : actual + " " + palabra;
      if (calcularAncho(font, size, candidato) <= maxWidth) {
        actual.setLength(0);
        actual.append(candidato);
      } else {
        if (!actual.isEmpty()) {
          lineas.add(actual.toString());
          actual.setLength(0);
        }
        actual.append(palabra);
      }
    }
    if (!actual.isEmpty()) {
      lineas.add(actual.toString());
    }
    return lineas;
  }

  private float calcularAncho(PDType1Font font, float size, String text) {
    try {
      return font.getStringWidth(sanitizar(text)) * size / 1000f;
    } catch (Exception e) {
      return text.length() * size * 0.5f;
    }
  }

  private String concatenar(String apePat, String apeMat, String nombres, boolean apellidosPrimero) {
    String pat = apePat == null ? "" : apePat.trim();
    String mat = apeMat == null ? "" : apeMat.trim();
    String nom = nombres == null ? "" : nombres.trim();
    String res = apellidosPrimero
        ? (pat + " " + mat + ", " + nom).trim()
        : (nom + " " + pat + " " + mat).trim();
    return res.equals(",") || res.isEmpty() ? "-" : res;
  }

  private String concatenarGradoSeccion(String nivel, String grado, String seccion) {
    String g = valorSeguro(grado);
    String s = seccion != null && !seccion.isBlank() ? "Sección " + seccion.trim() : "";
    String n = nivel != null && !nivel.isBlank() ? nivel.trim() + " - " : "";
    return (n + g + (s.isEmpty() ? "" : " · " + s)).trim();
  }

  private String etiquetaEstado(String estado) {
    return switch (estado) {
      case "MATRICULADO" -> "MATRICULADO";
      case "RESERVADO" -> "RESERVADO";
      case "TRASLADADO" -> "TRASLADADO";
      case "RETIRADO" -> "RETIRADO";
      case "CANCELADA" -> "CANCELADA";
      default -> valorSeguro(estado);
    };
  }

  private String etiquetaEstadoPago(EstadoPagoMatriculaFicha estado) {
    if (estado == null) return "Pendiente";
    return switch (estado) {
      case PAGADO -> "Pagado";
      case PARCIAL -> "Pago parcial";
      case PENDIENTE, SIN_OBLIGACION -> "En espera de pago";
    };
  }

  private String valorSeguro(Object value) {
    if (value == null) return "-";
    String s = String.valueOf(value).trim();
    return s.isEmpty() ? "-" : s;
  }

  private String sanitizar(String text) {
    if (text == null) return "";
    return text.replaceAll("[^\\x20-\\x7E\\xA0-\\xFF]", " ").trim();
  }
}
