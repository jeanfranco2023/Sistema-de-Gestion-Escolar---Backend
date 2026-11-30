package com.colegio.shuji.matricula.infrastructure.adapter;

import com.colegio.shuji.matricula.application.dto.out.HorarioPortalResponseDto;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Component;

@Component
public class HorarioEscolarPdfAdapter {

  private static final Color AZUL_INSTITUCIONAL = new Color(20, 33, 61);
  private static final Color DORADO = new Color(198, 161, 91);
  private static final Color GRIS_FONDO = new Color(244, 247, 251);
  private static final Color GRIS_BORDE = new Color(214, 222, 234);

  public byte[] generarPdf(
      String estudianteNombre, String seccionLabel, Integer anio, List<HorarioPortalResponseDto> bloques) {
    try (PDDocument doc = new PDDocument();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      PDPage page = new PDPage(PDRectangle.A4);
      doc.addPage(page);

      PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
      PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

      try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
        float w = page.getMediaBox().getWidth();
        float h = page.getMediaBox().getHeight();

        // Cabecera institucional
        cs.setNonStrokingColor(AZUL_INSTITUCIONAL);
        cs.addRect(0, h - 92, w, 92);
        cs.fill();
        cs.setNonStrokingColor(DORADO);
        cs.addRect(0, h - 96, w, 4);
        cs.fill();

        cs.beginText();
        cs.setFont(bold, 15);
        cs.setNonStrokingColor(Color.WHITE);
        cs.newLineAtOffset(40, h - 40);
        cs.showText("I.E.P. SHUJI KITAMURA — HORARIO ESCOLAR SEMANAL");
        cs.endText();

        cs.beginText();
        cs.setFont(regular, 10);
        cs.setNonStrokingColor(new Color(220, 232, 247));
        cs.newLineAtOffset(40, h - 60);
        cs.showText(limpiar("Estudiante: " + estudianteNombre + "  |  Seccion: " + seccionLabel + "  |  Anio: " + (anio != null ? anio : "")));
        cs.endText();

        float y = h - 125;
        float[] cols = {75, 85, 165, 65, 125};
        String[] headers = {"Dia", "Horario", "Curso / Bloque", "Aula", "Docente"};

        // Encabezado tabla
        cs.setNonStrokingColor(GRIS_FONDO);
        cs.addRect(40, y - 18, 515, 22);
        cs.fill();
        cs.setStrokingColor(GRIS_BORDE);
        cs.addRect(40, y - 18, 515, 22);
        cs.stroke();

        float x = 44;
        for (int i = 0; i < headers.length; i++) {
          cs.beginText();
          cs.setFont(bold, 9);
          cs.setNonStrokingColor(AZUL_INSTITUCIONAL);
          cs.newLineAtOffset(x, y - 11);
          cs.showText(headers[i]);
          cs.endText();
          x += cols[i];
        }
        y -= 22;

        List<HorarioPortalResponseDto> lista = bloques == null ? List.of() : bloques;
        for (HorarioPortalResponseDto b : lista) {
          if (y < 60) {
            break;
          }
          cs.setStrokingColor(GRIS_BORDE);
          cs.addRect(40, y - 18, 515, 20);
          cs.stroke();

          String curso = b.esRecreo() ? "Recreo / Descanso" : b.cursoNombre();
          String docente =
              b.esRecreo()
                  ? "-"
                  : (b.docenteSuplenteNombre() != null && !b.docenteSuplenteNombre().isBlank()
                      ? b.docenteSuplenteNombre() + " (Sup.)"
                      : b.docenteTitularNombre());
          String[] vals = {
            recortar(b.diaNombre(), 12),
            recortar(b.horaInicio() + " - " + b.horaFin(), 14),
            recortar(curso, 30),
            recortar(b.aulaCodigo() == null || b.aulaCodigo().isBlank() ? "-" : b.aulaCodigo(), 10),
            recortar(docente, 24)
          };

          x = 44;
          for (int i = 0; i < vals.length; i++) {
            cs.beginText();
            cs.setFont(i == 0 ? bold : regular, 8.5f);
            cs.setNonStrokingColor(Color.DARK_GRAY);
            cs.newLineAtOffset(x, y - 12);
            cs.showText(limpiar(vals[i]));
            cs.endText();
            x += cols[i];
          }
          y -= 20;
        }
      }

      doc.save(out);
      return out.toByteArray();
    } catch (IOException ex) {
      throw new IllegalStateException("No se pudo generar el PDF del horario escolar", ex);
    }
  }

  private String recortar(String texto, int max) {
    if (texto == null) return "";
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
