package com.colegio.shuji.matricula.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.colegio.shuji.asistencia.application.dto.out.SalidaEstudianteResponseDto;
import com.colegio.shuji.matricula.application.dto.out.DocentePortalResponseDto;
import com.colegio.shuji.matricula.application.dto.out.HorarioPortalResponseDto;
import com.colegio.shuji.matricula.application.dto.out.IncidenciaPortalResponseDto;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PortalFamiliarCorreoHtmlBuilderTest {

  private final PortalFamiliarCorreoHtmlBuilder.DatosEstudiante est =
      new PortalFamiliarCorreoHtmlBuilder.DatosEstudiante(
          "JEAN FRANCO QUISPE ZARZO", "5° de Secundaria A", "2027", "MAT-2027-185");

  @Test
  void normalizaSeccionesConAliasYFallback() {
    assertEquals("HORARIO", PortalFamiliarCorreoHtmlBuilder.normalizarSeccion("horario"));
    assertEquals("HORARIO", PortalFamiliarCorreoHtmlBuilder.normalizarSeccion("HORARIO_DOCENTES"));
    assertEquals("NOTAS", PortalFamiliarCorreoHtmlBuilder.normalizarSeccion("NOTAS"));
    assertEquals("ASISTENCIA", PortalFamiliarCorreoHtmlBuilder.normalizarSeccion("ASISTENCIA"));
    assertEquals("INCIDENCIAS", PortalFamiliarCorreoHtmlBuilder.normalizarSeccion("INCIDENCIAS"));
    assertEquals("TRAMITES", PortalFamiliarCorreoHtmlBuilder.normalizarSeccion("TRAMITES"));
    assertEquals("CALENDARIO", PortalFamiliarCorreoHtmlBuilder.normalizarSeccion("CALENDARIO"));
    assertEquals(
        "SALUD_CONSTANCIAS",
        PortalFamiliarCorreoHtmlBuilder.normalizarSeccion("SALUD_CONSTANCIAS"));
    assertEquals("RESUMEN", PortalFamiliarCorreoHtmlBuilder.normalizarSeccion(null));
    assertEquals("RESUMEN", PortalFamiliarCorreoHtmlBuilder.normalizarSeccion("otra"));
  }

  @Test
  void generaHtmlEspecificoDeHorarioYDocentesConFormatoInstitucional() {
    var horario =
        List.of(
            new HorarioPortalResponseDto(
                1, "Lunes", "08:00", "08:45", false, "Matemática", "A-101", "Prof. Ana", "Prof. Luis", "Licencia"),
            new HorarioPortalResponseDto(
                1, "Lunes", "10:15", "10:45", true, "", "", "", null, null));
    var docentes =
        List.of(
            new DocentePortalResponseDto(
                10L, "Matemática", "A-101", 5L, "Prof. Ana", "ana@shuji.edu.pe", "Prof. Luis", "LICENCIA", "2027-04-30"));

    String html =
        PortalFamiliarCorreoHtmlBuilder.construirPlantilla(
            est,
            "Horario y Docentes",
            "Horario Escolar y Plana Docente",
            "Distribución semanal",
            PortalFamiliarCorreoHtmlBuilder.cuerpoHorarioYDocentes(horario, docentes));

    assertTrue(html.contains("I.E.P. SHUJI KITAMURA"));
    assertTrue(html.contains("Horario Escolar y Plana Docente"));
    assertTrue(html.contains("Matemática"));
    assertTrue(html.contains("Prof. Ana"));
    assertTrue(html.contains("Suplente: Prof. Luis"));
    assertTrue(html.contains("Recreo / Descanso"));
    assertTrue(html.contains("ana@shuji.edu.pe"));
    assertFalse(html.contains("Cuotas pendientes"));
  }

  @Test
  void generaHtmlEspecificoParaNotasAsistenciaIncidenciasTramitesCalendarioYSalud() {
    String notas =
        PortalFamiliarCorreoHtmlBuilder.cuerpoNotas(
            List.of(
                Map.of(
                    "periodo", "I Bimestre",
                    "area", "Comunicación",
                    "competencia", "Lee diversos tipos de textos",
                    "nota", "AD",
                    "conclusion", "Excelente comprensión")));
    assertTrue(notas.contains("Logro destacado (AD)"));
    assertTrue(notas.contains("Comunicación"));

    String asistencia =
        PortalFamiliarCorreoHtmlBuilder.cuerpoAsistenciaYSalidas(
            12,
            1,
            0,
            List.of(Map.of("fecha", "2027-03-10", "hora", "07:55", "estado", "PRESENTE", "motivo", "")),
            List.of(
                new SalidaEstudianteResponseDto(
                    1L,
                    185L,
                    10L,
                    est.nombre(),
                    "73602652",
                    est.seccion(),
                    "ANTICIPADA",
                    OffsetDateTime.of(2027, 3, 11, 15, 0, 0, 0, ZoneOffset.UTC),
                    "Cita médica",
                    "Carlos Quispe",
                    "12345678",
                    "Padre",
                    null,
                    2L,
                    "Auxiliar")));
    assertTrue(asistencia.contains("Presentes"));
    assertTrue(asistencia.contains("Cita médica"));

    String incidencias =
        PortalFamiliarCorreoHtmlBuilder.cuerpoIncidencias(
            List.of(
                new IncidenciaPortalResponseDto(
                    1L, "LEVE", "LEVE", "<script>alert(1)</script>", null, "ABIERTA", true, null)));
    assertFalse(incidencias.contains("<script>"));
    assertTrue(incidencias.contains("&lt;script&gt;"));
    assertTrue(incidencias.contains("Requiere citación familiar"));

    String tramites =
        PortalFamiliarCorreoHtmlBuilder.cuerpoTramites(
            List.of(Map.of("fechaInasistencia", "2027-03-12", "motivo", "Salud", "estado", "APROBADA", "respuestaRevision", "OK")),
            List.of(Map.of("fechaPropuesta", "2027-03-15", "destinatarioRol", "TUTOR", "motivo", "Seguimiento", "estado", "PROGRAMADA", "acuerdosActa", "")));
    assertTrue(tramites.contains("Justificaciones de inasistencia"));
    assertTrue(tramites.contains("TUTOR"));

    String calendario =
        PortalFamiliarCorreoHtmlBuilder.cuerpoCalendario(
            List.of(Map.of("fechaInicio", "2027-04-01", "fechaFin", "2027-04-01", "tipoEvento", "REUNION", "titulo", "Reunión de padres", "descripcion", "Entrega de libretas")));
    assertTrue(calendario.contains("Reunión de padres"));

    String salud =
        PortalFamiliarCorreoHtmlBuilder.cuerpoSaludYConstancias(
            Map.of("grupoSanguineo", "O+", "alergias", "Ninguna", "contactoEmergenciaNombre", "María", "contactoEmergenciaTelefono", "999888777"),
            "MATRICULADO",
            0);
    assertTrue(salud.contains("O+"));
    assertTrue(salud.contains("apto no adeudo"));
  }
}
