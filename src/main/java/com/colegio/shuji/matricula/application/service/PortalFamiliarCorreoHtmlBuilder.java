package com.colegio.shuji.matricula.application.service;

import com.colegio.shuji.asistencia.application.dto.out.SalidaEstudianteResponseDto;
import com.colegio.shuji.matricula.application.dto.out.DocentePortalResponseDto;
import com.colegio.shuji.matricula.application.dto.out.HorarioPortalResponseDto;
import com.colegio.shuji.matricula.application.dto.out.IncidenciaPortalResponseDto;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class PortalFamiliarCorreoHtmlBuilder {

  private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");
  private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
  private static final DateTimeFormatter FMT_FECHA_HORA =
      DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

  private PortalFamiliarCorreoHtmlBuilder() {}

  record DatosEstudiante(String nombre, String seccion, String anio, String codigoMatricula) {}

  static String construirPlantilla(
      DatosEstudiante est, String categoria, String titulo, String subtitulo, String cuerpoHtml) {
    String fechaEmision = LocalDate.now(ZONA_LIMA).format(FMT_FECHA);
    return """
        <!DOCTYPE html>
        <html lang="es">
        <head><meta charset="UTF-8" /></head>
        <body style="margin:0;padding:0;background-color:#f1f5f9;font-family:'Segoe UI',Arial,Helvetica,sans-serif;color:#1e293b;">
          <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="background-color:#f1f5f9;padding:24px 12px;">
            <tr>
              <td align="center">
                <table role="presentation" width="680" cellspacing="0" cellpadding="0" style="max-width:680px;width:100%%;background-color:#ffffff;border-radius:14px;overflow:hidden;border:1px solid #e2e8f0;box-shadow:0 4px 18px rgba(15,23,42,0.06);">
                  <tr>
                    <td style="background-color:#14213d;padding:24px 28px;border-bottom:4px solid #d97706;">
                      <p style="margin:0;font-size:11px;font-weight:700;letter-spacing:1.2px;text-transform:uppercase;color:#fbbf24;">I.E.P. SHUJI KITAMURA · PORTAL FAMILIAR</p>
                      <h1 style="margin:6px 0 4px 0;font-size:21px;line-height:1.25;font-weight:800;color:#ffffff;">%s</h1>
                      <p style="margin:0;font-size:13px;color:#cbd5e1;">%s</p>
                    </td>
                  </tr>
                  <tr>
                    <td style="padding:18px 28px;background-color:#f8fafc;border-bottom:1px solid #e2e8f0;">
                      <table role="presentation" width="100%%" cellspacing="0" cellpadding="0">
                        <tr>
                          <td style="padding:3px 0;font-size:13px;color:#475569;">
                            <strong style="color:#0f172a;">Estudiante:</strong> %s
                          </td>
                          <td align="right" style="padding:3px 0;font-size:12px;color:#64748b;">
                            <strong>Emisión:</strong> %s
                          </td>
                        </tr>
                        <tr>
                          <td style="padding:3px 0;font-size:13px;color:#475569;">
                            <strong style="color:#0f172a;">Grado / Sección:</strong> %s &nbsp;·&nbsp; <strong style="color:#0f172a;">Año lectivo:</strong> %s
                          </td>
                          <td align="right" style="padding:3px 0;font-size:12px;color:#64748b;">
                            <span style="display:inline-block;background-color:#e0f2fe;color:#0369a1;font-weight:700;padding:2px 9px;border-radius:999px;font-size:11px;">%s</span>
                          </td>
                        </tr>
                      </table>
                    </td>
                  </tr>
                  <tr>
                    <td style="padding:24px 28px;">
                      %s
                    </td>
                  </tr>
                  <tr>
                    <td style="background-color:#f8fafc;padding:16px 28px;border-top:1px solid #e2e8f0;font-size:12px;color:#64748b;line-height:1.5;">
                      Este correo fue generado automáticamente desde el <strong>Portal Familiar de la I.E.P. Shuji Kitamura</strong> a solicitud del apoderado.<br/>
                      Para consultas adicionales, comuníquese con Secretaría o ingrese a su portal institucional.
                    </td>
                  </tr>
                </table>
              </td>
            </tr>
          </table>
        </body>
        </html>
        """
        .formatted(
            esc(titulo),
            esc(subtitulo),
            esc(est.nombre()),
            esc(fechaEmision),
            esc(est.seccion()),
            esc(est.anio()),
            esc(categoria),
            cuerpoHtml);
  }

  static String cuerpoHorarioYDocentes(
      List<HorarioPortalResponseDto> horario, List<DocentePortalResponseDto> docentes) {
    StringBuilder sb = new StringBuilder();
    sb.append(tituloBloque("Horario semanal de clases"));
    if (horario == null || horario.isEmpty()) {
      sb.append(vacio("No se registran bloques horarios asignados para la sección actual."));
    } else {
      Map<String, Map<Integer, HorarioPortalResponseDto>> filas = new LinkedHashMap<>();
      boolean haySabado = false;
      for (HorarioPortalResponseDto h : horario) {
        if (h.diaSemana() != null && h.diaSemana() == 6) {
          haySabado = true;
        }
        String franja = safe(h.horaInicio()) + " - " + safe(h.horaFin());
        filas.computeIfAbsent(franja, k -> new LinkedHashMap<>())
            .put(h.diaSemana() != null ? h.diaSemana() : 0, h);
      }
      int maxDia = haySabado ? 6 : 5;
      String[] dias = {"Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado"};
      sb.append(
          "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"border-collapse:collapse;font-size:12px;margin-bottom:22px;border:1px solid #e2e8f0;\">");
      sb.append("<thead><tr style=\"background-color:#14213d;color:#ffffff;\">");
      sb.append("<th align=\"left\" style=\"padding:8px 10px;border:1px solid #1e293b;\">Hora</th>");
      for (int d = 0; d < maxDia; d++) {
        sb.append("<th align=\"left\" style=\"padding:8px 8px;border:1px solid #1e293b;\">")
            .append(dias[d])
            .append("</th>");
      }
      sb.append("</tr></thead><tbody>");
      for (Map.Entry<String, Map<Integer, HorarioPortalResponseDto>> entry : filas.entrySet()) {
        boolean esRecreo =
            entry.getValue().values().stream().anyMatch(HorarioPortalResponseDto::esRecreo);
        sb.append("<tr>");
        sb.append(
                "<td style=\"padding:8px 10px;border:1px solid #e2e8f0;background-color:#f8fafc;font-weight:700;white-space:nowrap;color:#0f172a;\">")
            .append(esc(entry.getKey()))
            .append("</td>");
        if (esRecreo) {
          sb.append("<td colspan=\"")
              .append(maxDia)
              .append(
                  "\" align=\"center\" style=\"padding:8px;border:1px solid #e2e8f0;background-color:#fef3c7;color:#92400e;font-weight:700;\">Recreo / Descanso</td>");
        } else {
          for (int dia = 1; dia <= maxDia; dia++) {
            HorarioPortalResponseDto b = entry.getValue().get(dia);
            sb.append("<td valign=\"top\" style=\"padding:7px 8px;border:1px solid #e2e8f0;\">");
            if (b == null || safe(b.cursoNombre()).isBlank()) {
              sb.append("<span style=\"color:#94a3b8;\">—</span>");
            } else {
              sb.append("<div style=\"font-weight:700;color:#0f172a;\">")
                  .append(esc(b.cursoNombre()))
                  .append("</div>");
              if (!safe(b.docenteTitularNombre()).isBlank()) {
                sb.append("<div style=\"font-size:11px;color:#475569;margin-top:2px;\">")
                    .append(esc(b.docenteTitularNombre()))
                    .append("</div>");
              }
              if (!safe(b.aulaCodigo()).isBlank()) {
                sb.append("<div style=\"font-size:10px;color:#64748b;\">Aula ")
                    .append(esc(b.aulaCodigo()))
                    .append("</div>");
              }
              if (!safe(b.docenteSuplenteNombre()).isBlank()) {
                sb.append(
                        "<div style=\"margin-top:3px;font-size:10px;background-color:#fef3c7;color:#92400e;padding:2px 5px;border-radius:4px;font-weight:700;\">Suplente: ")
                    .append(esc(b.docenteSuplenteNombre()))
                    .append("</div>");
              }
            }
            sb.append("</td>");
          }
        }
        sb.append("</tr>");
      }
      sb.append("</tbody></table>");
    }

    sb.append(tituloBloque("Plana docente asignada"));
    if (docentes == null || docentes.isEmpty()) {
      sb.append(vacio("No se registran docentes asignados para la sección actual."));
    } else {
      sb.append(
          "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"border-collapse:collapse;font-size:12px;border:1px solid #e2e8f0;\">");
      sb.append(
          "<thead><tr style=\"background-color:#f8fafc;color:#334155;\">"
              + "<th align=\"left\" style=\"padding:9px 10px;border:1px solid #e2e8f0;\">Área / Curso</th>"
              + "<th align=\"left\" style=\"padding:9px 10px;border:1px solid #e2e8f0;\">Docente titular</th>"
              + "<th align=\"left\" style=\"padding:9px 10px;border:1px solid #e2e8f0;\">Correo</th>"
              + "<th align=\"left\" style=\"padding:9px 10px;border:1px solid #e2e8f0;\">Aula / Estado</th>"
              + "</tr></thead><tbody>");
      for (DocentePortalResponseDto d : docentes) {
        sb.append("<tr>");
        sb.append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;font-weight:700;color:#0f172a;\">")
            .append(esc(d.cursoNombre()))
            .append("</td>");
        sb.append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;\">")
            .append(esc(d.docenteTitularNombre()))
            .append("</td>");
        sb.append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;color:#0369a1;\">")
            .append(esc(orDash(d.docenteTitularCorreo())))
            .append("</td>");
        sb.append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;\">");
        sb.append("Aula ").append(esc(orDash(d.aulaCodigo())));
        if (!safe(d.docenteSuplenteNombre()).isBlank()) {
          sb.append("<br/><span style=\"font-size:11px;color:#b45309;font-weight:700;\">Suplente: ")
              .append(esc(d.docenteSuplenteNombre()))
              .append(
                  !safe(d.suplenciaHasta()).isBlank()
                      ? " (hasta " + esc(d.suplenciaHasta()) + ")"
                      : "")
              .append("</span>");
        }
        sb.append("</td></tr>");
      }
      sb.append("</tbody></table>");
    }
    return sb.toString();
  }

  static String cuerpoNotas(List<Map<String, Object>> calificaciones) {
    StringBuilder sb = new StringBuilder();
    if (calificaciones == null || calificaciones.isEmpty()) {
      sb.append(tituloBloque("Calificaciones CNEB"));
      sb.append(vacio("Aún no se registran calificaciones CNEB para esta matrícula."));
      return sb.toString();
    }

    long ad = 0, a = 0, b = 0, c = 0;
    for (Map<String, Object> row : calificaciones) {
      String nota = safe(row.get("nota"));
      switch (nota) {
        case "AD" -> ad++;
        case "A" -> a++;
        case "B" -> b++;
        case "C" -> c++;
        default -> {}
      }
    }
    sb.append(tituloBloque("Resumen de logros CNEB"));
    sb.append(
        kpiGrid(
            new String[][] {
              {"Logro destacado (AD)", String.valueOf(ad), "#065f46", "#d1fae5"},
              {"Logro esperado (A)", String.valueOf(a), "#075985", "#e0f2fe"},
              {"En proceso (B)", String.valueOf(b), "#92400e", "#fef3c7"},
              {"En inicio (C)", String.valueOf(c), "#9f1239", "#ffe4e6"}
            }));

    sb.append(tituloBloque("Detalle de evaluaciones registradas"));
    sb.append(
        "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"border-collapse:collapse;font-size:12px;border:1px solid #e2e8f0;\">");
    sb.append(
        "<thead><tr style=\"background-color:#14213d;color:#ffffff;\">"
            + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #1e293b;\">Bimestre</th>"
            + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #1e293b;\">Área curricular</th>"
            + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #1e293b;\">Competencia</th>"
            + "<th align=\"center\" style=\"padding:8px 10px;border:1px solid #1e293b;\">Nota</th>"
            + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #1e293b;\">Conclusión descriptiva</th>"
            + "</tr></thead><tbody>");
    for (Map<String, Object> row : calificaciones) {
      String nota = safe(row.get("nota"));
      String badgeColor =
          switch (nota) {
            case "AD" -> "background-color:#d1fae5;color:#065f46;";
            case "A" -> "background-color:#e0f2fe;color:#075985;";
            case "B" -> "background-color:#fef3c7;color:#92400e;";
            case "C" -> "background-color:#ffe4e6;color:#9f1239;";
            default -> "background-color:#f1f5f9;color:#334155;";
          };
      sb.append("<tr>")
          .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;white-space:nowrap;\">")
          .append(esc(safe(row.get("periodo"))))
          .append("</td>")
          .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;font-weight:700;color:#0f172a;\">")
          .append(esc(safe(row.get("area"))))
          .append("</td>")
          .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;\">")
          .append(esc(safe(row.get("competencia"))))
          .append("</td>")
          .append("<td align=\"center\" style=\"padding:8px 10px;border:1px solid #e2e8f0;\">")
          .append("<span style=\"display:inline-block;padding:2px 9px;border-radius:999px;font-weight:800;")
          .append(badgeColor)
          .append("\">")
          .append(esc(nota))
          .append("</span></td>")
          .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;color:#475569;\">")
          .append(esc(orDash(safe(row.get("conclusion")))))
          .append("</td></tr>");
    }
    sb.append("</tbody></table>");
    return sb.toString();
  }

  static String cuerpoAsistenciaYSalidas(
      long presentes,
      long tardanzas,
      long faltas,
      List<Map<String, Object>> ultimasAsistencias,
      List<SalidaEstudianteResponseDto> salidas) {
    StringBuilder sb = new StringBuilder();
    sb.append(tituloBloque("Resumen de asistencia y salidas"));
    sb.append(
        kpiGrid(
            new String[][] {
              {"Presentes", String.valueOf(presentes), "#065f46", "#d1fae5"},
              {"Tardanzas", String.valueOf(tardanzas), "#92400e", "#fef3c7"},
              {"Faltas", String.valueOf(faltas), "#9f1239", "#ffe4e6"},
              {"Salidas", String.valueOf(salidas != null ? salidas.size() : 0), "#075985", "#e0f2fe"}
            }));

    sb.append(tituloBloque("Últimos registros de asistencia en aula"));
    if (ultimasAsistencias == null || ultimasAsistencias.isEmpty()) {
      sb.append(vacio("No se registran marcas de asistencia de aula hasta la fecha."));
    } else {
      sb.append(
          "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"border-collapse:collapse;font-size:12px;margin-bottom:20px;border:1px solid #e2e8f0;\">");
      sb.append(
          "<thead><tr style=\"background-color:#f8fafc;color:#334155;\">"
              + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #e2e8f0;\">Fecha</th>"
              + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #e2e8f0;\">Hora</th>"
              + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #e2e8f0;\">Estado</th>"
              + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #e2e8f0;\">Observación / Justificación</th>"
              + "</tr></thead><tbody>");
      for (Map<String, Object> a : ultimasAsistencias) {
        sb.append("<tr>")
            .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;\">")
            .append(esc(formatearFechaObj(a.get("fecha"))))
            .append("</td>")
            .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;\">")
            .append(esc(orDash(safe(a.get("hora")))))
            .append("</td>")
            .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;font-weight:700;\">")
            .append(esc(safe(a.get("estado"))))
            .append("</td>")
            .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;color:#475569;\">")
            .append(esc(orDash(safe(a.get("motivo")))))
            .append("</td></tr>");
      }
      sb.append("</tbody></table>");
    }

    sb.append(tituloBloque("Salidas anticipadas y extracurriculares"));
    if (salidas == null || salidas.isEmpty()) {
      sb.append(vacio("No se registran salidas anticipadas ni extracurriculares."));
    } else {
      sb.append(
          "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"border-collapse:collapse;font-size:12px;border:1px solid #e2e8f0;\">");
      sb.append(
          "<thead><tr style=\"background-color:#f8fafc;color:#334155;\">"
              + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #e2e8f0;\">Fecha y hora</th>"
              + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #e2e8f0;\">Tipo</th>"
              + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #e2e8f0;\">Retirado por</th>"
              + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #e2e8f0;\">Motivo</th>"
              + "</tr></thead><tbody>");
      for (SalidaEstudianteResponseDto s : salidas) {
        String persona =
            safe(s.personaRetiraNombre())
                + (!safe(s.parentesco()).isBlank() ? " (" + s.parentesco() + ")" : "");
        sb.append("<tr>")
            .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;\">")
            .append(esc(formatearOffset(s.fechaHoraSalida())))
            .append("</td>")
            .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;font-weight:700;\">")
            .append(esc(orDash(s.tipoSalida())))
            .append("</td>")
            .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;\">")
            .append(esc(orDash(persona)))
            .append("</td>")
            .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;color:#475569;\">")
            .append(esc(orDash(s.motivo())))
            .append("</td></tr>");
      }
      sb.append("</tbody></table>");
    }
    return sb.toString();
  }

  static String cuerpoIncidencias(List<IncidenciaPortalResponseDto> incidencias) {
    StringBuilder sb = new StringBuilder();
    sb.append(tituloBloque("Historial de convivencia escolar"));
    if (incidencias == null || incidencias.isEmpty()) {
      sb.append(
          "<div style=\"padding:16px;border-radius:10px;background-color:#ecfdf5;border:1px solid #a7f3d0;color:#065f46;font-size:13px;\">"
              + "<strong>Sin incidencias registradas.</strong> El estudiante no presenta reportes de convivencia escolar en la matrícula vigente."
              + "</div>");
      return sb.toString();
    }
    sb.append(
        "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"border-collapse:collapse;font-size:12px;border:1px solid #e2e8f0;\">");
    sb.append(
        "<thead><tr style=\"background-color:#14213d;color:#ffffff;\">"
            + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #1e293b;\">Fecha</th>"
            + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #1e293b;\">Tipo / Gravedad</th>"
            + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #1e293b;\">Estado</th>"
            + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #1e293b;\">Descripción</th>"
            + "</tr></thead><tbody>");
    for (IncidenciaPortalResponseDto inc : incidencias) {
      sb.append("<tr>")
          .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;white-space:nowrap;\">")
          .append(esc(formatearOffset(inc.fechaOcurrencia())))
          .append("</td>")
          .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;font-weight:700;\">")
          .append(esc(orDash(inc.gravedad())))
          .append(
              inc.requiereCitacionFamiliar()
                  ? "<br/><span style=\"font-size:10px;color:#b91c1c;\">Requiere citación familiar</span>"
                  : "")
          .append("</td>")
          .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;\">")
          .append(esc(orDash(inc.estadoCaso())))
          .append("</td>")
          .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;color:#475569;\">")
          .append(esc(orDash(inc.descripcion())))
          .append("</td></tr>");
    }
    sb.append("</tbody></table>");
    return sb.toString();
  }

  static String cuerpoTramites(
      List<Map<String, Object>> justificaciones, List<Map<String, Object>> citas) {
    StringBuilder sb = new StringBuilder();
    sb.append(tituloBloque("Justificaciones de inasistencia"));
    if (justificaciones == null || justificaciones.isEmpty()) {
      sb.append(vacio("No se registran solicitudes de justificación."));
    } else {
      sb.append(
          "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"border-collapse:collapse;font-size:12px;margin-bottom:20px;border:1px solid #e2e8f0;\">");
      sb.append(
          "<thead><tr style=\"background-color:#f8fafc;color:#334155;\">"
              + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #e2e8f0;\">Fecha inasistencia</th>"
              + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #e2e8f0;\">Motivo</th>"
              + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #e2e8f0;\">Estado</th>"
              + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #e2e8f0;\">Respuesta institucional</th>"
              + "</tr></thead><tbody>");
      for (Map<String, Object> j : justificaciones) {
        sb.append("<tr>")
            .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;\">")
            .append(esc(formatearFechaObj(j.get("fechaInasistencia"))))
            .append("</td>")
            .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;font-weight:700;\">")
            .append(esc(orDash(safe(j.get("motivo")))))
            .append("</td>")
            .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;\">")
            .append(esc(orDash(safe(j.get("estado")))))
            .append("</td>")
            .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;color:#475569;\">")
            .append(esc(orDash(safe(j.get("respuestaRevision")))))
            .append("</td></tr>");
      }
      sb.append("</tbody></table>");
    }

    sb.append(tituloBloque("Citas y entrevistas con el colegio"));
    if (citas == null || citas.isEmpty()) {
      sb.append(vacio("No se registran citas ni entrevistas programadas."));
    } else {
      sb.append(
          "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"border-collapse:collapse;font-size:12px;border:1px solid #e2e8f0;\">");
      sb.append(
          "<thead><tr style=\"background-color:#f8fafc;color:#334155;\">"
              + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #e2e8f0;\">Fecha propuesta</th>"
              + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #e2e8f0;\">Área / Rol</th>"
              + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #e2e8f0;\">Estado</th>"
              + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #e2e8f0;\">Motivo / Acuerdos</th>"
              + "</tr></thead><tbody>");
      for (Map<String, Object> c : citas) {
        String motivoAcuerdos = safe(c.get("motivo"));
        String acuerdos = safe(c.get("acuerdosActa"));
        if (!acuerdos.isBlank()) {
          motivoAcuerdos = motivoAcuerdos + " · Acuerdos: " + acuerdos;
        }
        sb.append("<tr>")
            .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;\">")
            .append(esc(formatearFechaObj(c.get("fechaPropuesta"))))
            .append("</td>")
            .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;font-weight:700;\">")
            .append(esc(orDash(safe(c.get("destinatarioRol")))))
            .append("</td>")
            .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;\">")
            .append(esc(orDash(safe(c.get("estado")))))
            .append("</td>")
            .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;color:#475569;\">")
            .append(esc(orDash(motivoAcuerdos)))
            .append("</td></tr>");
      }
      sb.append("</tbody></table>");
    }
    return sb.toString();
  }

  static String cuerpoCalendario(List<Map<String, Object>> eventos) {
    StringBuilder sb = new StringBuilder();
    sb.append(tituloBloque("Agenda y calendario escolar institucional"));
    if (eventos == null || eventos.isEmpty()) {
      sb.append(vacio("No se registran eventos publicados en el calendario escolar."));
      return sb.toString();
    }
    sb.append(
        "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"border-collapse:collapse;font-size:12px;border:1px solid #e2e8f0;\">");
    sb.append(
        "<thead><tr style=\"background-color:#14213d;color:#ffffff;\">"
            + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #1e293b;\">Fecha</th>"
            + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #1e293b;\">Tipo</th>"
            + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #1e293b;\">Evento</th>"
            + "<th align=\"left\" style=\"padding:8px 10px;border:1px solid #1e293b;\">Detalle</th>"
            + "</tr></thead><tbody>");
    for (Map<String, Object> ev : eventos) {
      String inicio = formatearFechaObj(ev.get("fechaInicio"));
      String fin = formatearFechaObj(ev.get("fechaFin"));
      String rango = (!fin.isBlank() && !fin.equals(inicio)) ? inicio + " al " + fin : inicio;
      sb.append("<tr>")
          .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;white-space:nowrap;\">")
          .append(esc(orDash(rango)))
          .append("</td>")
          .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;font-weight:700;color:#1d4ed8;\">")
          .append(esc(orDash(safe(ev.get("tipoEvento")))))
          .append("</td>")
          .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;font-weight:700;color:#0f172a;\">")
          .append(esc(orDash(safe(ev.get("titulo")))))
          .append("</td>")
          .append("<td style=\"padding:8px 10px;border:1px solid #e2e8f0;color:#475569;\">")
          .append(esc(orDash(safe(ev.get("descripcion")))))
          .append("</td></tr>");
    }
    sb.append("</tbody></table>");
    return sb.toString();
  }

  static String cuerpoSaludYConstancias(
      Map<String, Object> fichaSalud, String estadoMatricula, long cuotasPendientes) {
    StringBuilder sb = new StringBuilder();
    sb.append(tituloBloque("Ficha médica y contacto de emergencia"));
    sb.append(
        "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" style=\"border-collapse:collapse;font-size:13px;margin-bottom:20px;border:1px solid #e2e8f0;\">");
    sb.append(filaDetalle("Grupo sanguíneo", safe(fichaSalud.get("grupoSanguineo"))));
    sb.append(filaDetalle("Alergias", safe(fichaSalud.get("alergias"))));
    sb.append(filaDetalle("Medicamentos", safe(fichaSalud.get("medicamentos"))));
    sb.append(filaDetalle("Seguro médico", safe(fichaSalud.get("seguroMedico"))));
    String contacto = safe(fichaSalud.get("contactoEmergenciaNombre"));
    String tel = safe(fichaSalud.get("contactoEmergenciaTelefono"));
    if (!tel.isBlank()) {
      contacto = contacto.isBlank() ? tel : contacto + " (" + tel + ")";
    }
    sb.append(filaDetalle("Contacto de emergencia", contacto));
    sb.append(filaDetalle("Observaciones médicas", safe(fichaSalud.get("observaciones"))));
    sb.append("</table>");

    sb.append(tituloBloque("Estado para emisión de constancias"));
    sb.append(
        kpiGrid(
            new String[][] {
              {"Estado de matrícula", orDash(estadoMatricula), "#075985", "#e0f2fe"},
              {
                "Situación económica",
                cuotasPendientes == 0
                    ? "Al día (apto no adeudo)"
                    : cuotasPendientes + " cuota(s) pendiente(s)",
                cuotasPendientes == 0 ? "#065f46" : "#92400e",
                cuotasPendientes == 0 ? "#d1fae5" : "#fef3c7"
              }
            }));
    return sb.toString();
  }

  static String cuerpoResumenGeneral(
      long presentes,
      long tardanzas,
      long faltas,
      long salidas,
      long incidencias,
      long cuotasPendientes) {
    StringBuilder sb = new StringBuilder();
    sb.append(tituloBloque("Indicadores generales del estudiante"));
    sb.append(
        kpiGrid(
            new String[][] {
              {"Asistencias presentes", String.valueOf(presentes), "#065f46", "#d1fae5"},
              {"Tardanzas", String.valueOf(tardanzas), "#92400e", "#fef3c7"},
              {"Faltas registradas", String.valueOf(faltas), "#9f1239", "#ffe4e6"}
            }));
    sb.append(
        kpiGrid(
            new String[][] {
              {"Salidas registradas", String.valueOf(salidas), "#075985", "#e0f2fe"},
              {"Incidencias convivencia", String.valueOf(incidencias), "#6b21a8", "#f3e8ff"},
              {"Cuotas pendientes", String.valueOf(cuotasPendientes), "#1e293b", "#f1f5f9"}
            }));
    return sb.toString();
  }

  private static String tituloBloque(String texto) {
    return "<h2 style=\"margin:0 0 12px 0;font-size:15px;font-weight:800;color:#14213d;border-left:4px solid #d97706;padding-left:10px;\">"
        + esc(texto)
        + "</h2>";
  }

  private static String vacio(String texto) {
    return "<p style=\"margin:0 0 18px 0;padding:12px 14px;background-color:#f8fafc;border:1px dashed #cbd5e1;border-radius:8px;font-size:13px;color:#64748b;\">"
        + esc(texto)
        + "</p>";
  }

  private static String filaDetalle(String etiqueta, String valor) {
    return "<tr>"
        + "<td width=\"36%\" style=\"padding:9px 12px;border:1px solid #e2e8f0;background-color:#f8fafc;font-weight:700;color:#334155;\">"
        + esc(etiqueta)
        + "</td>"
        + "<td style=\"padding:9px 12px;border:1px solid #e2e8f0;color:#0f172a;\">"
        + esc(orDash(valor))
        + "</td></tr>";
  }

  private static String kpiGrid(String[][] items) {
    StringBuilder sb = new StringBuilder();
    sb.append(
        "<table role=\"presentation\" width=\"100%\" cellspacing=\"8\" cellpadding=\"0\" style=\"margin:0 -8px 16px -8px;\"><tr>");
    int pct = 100 / Math.max(1, items.length);
    for (String[] item : items) {
      sb.append("<td width=\"")
          .append(pct)
          .append("%\" style=\"background-color:")
          .append(item[3])
          .append(";border-radius:10px;padding:12px 14px;text-align:center;\">")
          .append("<div style=\"font-size:11px;font-weight:700;color:")
          .append(item[2])
          .append(";text-transform:uppercase;letter-spacing:0.4px;\">")
          .append(esc(item[0]))
          .append("</div>")
          .append("<div style=\"font-size:20px;font-weight:800;color:")
          .append(item[2])
          .append(";margin-top:4px;\">")
          .append(esc(item[1]))
          .append("</div></td>");
    }
    sb.append("</tr></table>");
    return sb.toString();
  }

  private static String formatearOffset(OffsetDateTime odt) {
    if (odt == null) return "—";
    return odt.atZoneSameInstant(ZONA_LIMA).format(FMT_FECHA_HORA);
  }

  private static String formatearFechaObj(Object obj) {
    if (obj == null) return "";
    if (obj instanceof LocalDate ld) return ld.format(FMT_FECHA);
    if (obj instanceof java.sql.Date d) return d.toLocalDate().format(FMT_FECHA);
    if (obj instanceof java.sql.Timestamp ts) {
      return ts.toInstant().atZone(ZONA_LIMA).format(FMT_FECHA_HORA);
    }
    String s = obj.toString().trim();
    if (s.length() >= 10 && s.charAt(4) == '-' && s.charAt(7) == '-') {
      try {
        return LocalDate.parse(s.substring(0, 10)).format(FMT_FECHA);
      } catch (Exception ignored) {
        return s;
      }
    }
    return s;
  }

  static String normalizarSeccion(String seccion) {
    if (seccion == null || seccion.isBlank()) return "RESUMEN";
    return switch (seccion.trim().toUpperCase(Locale.ROOT)) {
      case "NOTAS" -> "NOTAS";
      case "HORARIO", "HORARIO_DOCENTES" -> "HORARIO";
      case "ASISTENCIA", "ASISTENCIA_SALIDAS" -> "ASISTENCIA";
      case "INCIDENCIAS", "CONVIVENCIA" -> "INCIDENCIAS";
      case "TRAMITES", "JUSTIFICACIONES", "CITAS" -> "TRAMITES";
      case "CALENDARIO" -> "CALENDARIO";
      case "SALUD_CONSTANCIAS", "SALUD", "CONSTANCIAS" -> "SALUD_CONSTANCIAS";
      default -> "RESUMEN";
    };
  }

  private static String safe(Object o) {
    return o == null ? "" : o.toString().trim();
  }

  private static String orDash(String s) {
    return (s == null || s.isBlank()) ? "No registrado" : s;
  }

  static String esc(String s) {
    if (s == null) return "";
    return s.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;");
  }
}
