package com.colegio.shuji.academico.application.service;

import com.colegio.shuji.shared.domain.exception.BusinessException;
import com.colegio.shuji.shared.domain.exception.ResourceNotFoundException;
import com.colegio.shuji.shared.infrastructure.mail.NotificacionCorreoRapidoService;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GestionEscolarIntegralService {

  private final JdbcTemplate jdbc;
  private final NotificacionCorreoRapidoService correoRapido;

  @Autowired
  public GestionEscolarIntegralService(
      JdbcTemplate jdbc,
      @Autowired(required = false) NotificacionCorreoRapidoService correoRapido) {
    this.jdbc = jdbc;
    this.correoRapido = correoRapido;
  }

  public GestionEscolarIntegralService(JdbcTemplate jdbc) {
    this(jdbc, null);
  }

  // ==================== 1. JUSTIFICACIONES DE APODERADOS ====================

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listarJustificaciones(Long matriculaId, String estado) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT j.id,
                   j.matricula_id AS "matriculaId",
                   j.fecha_inasistencia AS "fechaInasistencia",
                   j.motivo,
                   j.detalle,
                   j.estado,
                   j.respuesta_revision AS "respuestaRevision",
                   j.creado_en AS "creadoEn",
                   TRIM(COALESCE(e.apellido_paterno_estudiante,'') || ' ' || COALESCE(e.apellido_materno_estudiante,'') || ', ' || COALESCE(e.nombres_estudiante,'')) AS "estudianteNombre",
                   TRIM(COALESCE(g.nombre_grado,'') || ' ' || COALESCE(s.letra,'')) AS "seccionLabel"
            FROM public.justificaciones_apoderado j
            JOIN public.matriculas m ON m.id = j.matricula_id
            JOIN public.estudiantes e ON e.id = m.estudiante_id
            LEFT JOIN public.secciones s ON s.id = m.seccion_id
            LEFT JOIN public.grados g ON g.id = s.grado_id
            WHERE 1 = 1
            """);
    List<Object> params = new ArrayList<>();
    if (matriculaId != null) {
      sql.append(" AND j.matricula_id = ? ");
      params.add(matriculaId);
    }
    if (estado != null && !estado.isBlank()) {
      sql.append(" AND j.estado = ? ");
      params.add(estado.trim().toUpperCase(Locale.ROOT));
    }
    sql.append(" ORDER BY j.creado_en DESC, j.id DESC LIMIT 200 ");
    return jdbc.queryForList(sql.toString(), params.toArray());
  }

  @Transactional
  public Map<String, Object> crearJustificacion(
      Long matriculaId, LocalDate fechaInasistencia, String motivo, String detalle, Long actorId) {
    if (matriculaId == null || fechaInasistencia == null || motivo == null || motivo.isBlank()) {
      throw new BusinessException("Matrícula, fecha y motivo son obligatorios.");
    }
    Long id =
        jdbc.queryForObject(
            """
            INSERT INTO public.justificaciones_apoderado
              (matricula_id, fecha_inasistencia, motivo, detalle, estado, solicitado_por, creado_en)
            VALUES (?, ?, ?, ?, 'PENDIENTE', ?, NOW())
            RETURNING id
            """,
            Long.class,
            matriculaId,
            Date.valueOf(fechaInasistencia),
            motivo.trim(),
            detalle != null && !detalle.isBlank() ? detalle.trim() : null,
            actorId);

    return listarJustificaciones(matriculaId, null).stream()
        .filter(row -> Objects.equals(((Number) row.get("id")).longValue(), id))
        .findFirst()
        .orElseThrow(() -> new ResourceNotFoundException("Justificación no encontrada"));
  }

  @Transactional
  public Map<String, Object> resolverJustificacion(
      Long id, String estado, String respuesta, Long actorId) {
    String est = estado == null ? "" : estado.trim().toUpperCase(Locale.ROOT);
    if (!"APROBADA".equals(est) && !"RECHAZADA".equals(est)) {
      throw new BusinessException("Estado inválido. Use APROBADA o RECHAZADA.");
    }
    int rows =
        jdbc.update(
            """
            UPDATE public.justificaciones_apoderado
            SET estado = ?, respuesta_revision = ?, revisado_por = ?, revisado_en = NOW()
            WHERE id = ?
            """,
            est,
            respuesta != null && !respuesta.isBlank() ? respuesta.trim() : null,
            actorId,
            id);
    if (rows == 0) {
      throw new ResourceNotFoundException("Justificación no encontrada: " + id);
    }

    Map<String, Object> item =
        listarJustificaciones(null, null).stream()
            .filter(r -> Objects.equals(((Number) r.get("id")).longValue(), id))
            .findFirst()
            .orElse(Map.of("id", id, "estado", est));

    if (correoRapido != null && item.get("matriculaId") != null) {
      Long matId = ((Number) item.get("matriculaId")).longValue();
      notificarApoderadosMatricula(
          matId,
          "Justificación de inasistencia " + est.toLowerCase(Locale.ROOT),
          "<p>La solicitud de justificación de inasistencia de <strong>"
              + item.getOrDefault("estudianteNombre", "su hijo(a)")
              + "</strong> fue <strong>"
              + est
              + "</strong>.</p>"
              + (respuesta != null && !respuesta.isBlank()
                  ? "<p><strong>Observación:</strong> " + respuesta.trim() + "</p>"
                  : ""));
    }
    return item;
  }

  // ==================== 2. CITAS / ENTREVISTAS ====================

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listarCitas(Long matriculaId) {
    String sql =
        """
        SELECT c.id,
               c.matricula_id AS "matriculaId",
               c.destinatario_rol AS "destinatarioRol",
               c.docente_usuario_id AS "docenteUsuarioId",
               c.fecha_propuesta AS "fechaPropuesta",
               c.motivo,
               c.estado,
               c.acuerdos_acta AS "acuerdosActa",
               c.creado_en AS "creadoEn",
               TRIM(COALESCE(e.apellido_paterno_estudiante,'') || ' ' || COALESCE(e.apellido_materno_estudiante,'') || ', ' || COALESCE(e.nombres_estudiante,'')) AS "estudianteNombre"
        FROM public.citas_entrevistas c
        JOIN public.matriculas m ON m.id = c.matricula_id
        JOIN public.estudiantes e ON e.id = m.estudiante_id
        """
            + (matriculaId != null ? " WHERE c.matricula_id = ? " : "")
            + " ORDER BY c.fecha_propuesta DESC, c.id DESC LIMIT 200";
    return matriculaId != null ? jdbc.queryForList(sql, matriculaId) : jdbc.queryForList(sql);
  }

  @Transactional
  public Map<String, Object> crearCita(
      Long matriculaId,
      String destinatarioRol,
      Long docenteUsuarioId,
      OffsetDateTime fechaPropuesta,
      String motivo,
      Long actorId) {
    if (matriculaId == null || fechaPropuesta == null || motivo == null || motivo.isBlank()) {
      throw new BusinessException("Matrícula, fecha propuesta y motivo son obligatorios.");
    }
    String rolDest =
        destinatarioRol == null || destinatarioRol.isBlank()
            ? "TUTOR"
            : destinatarioRol.trim().toUpperCase(Locale.ROOT);
    Long id =
        jdbc.queryForObject(
            """
            INSERT INTO public.citas_entrevistas
              (matricula_id, solicitante_usuario_id, destinatario_rol, docente_usuario_id, fecha_propuesta, motivo, estado, creado_en)
            VALUES (?, ?, ?, ?, ?, ?, 'SOLICITADA', NOW())
            RETURNING id
            """,
            Long.class,
            matriculaId,
            actorId,
            rolDest,
            docenteUsuarioId,
            Timestamp.from(fechaPropuesta.toInstant()),
            motivo.trim());

    return listarCitas(matriculaId).stream()
        .filter(r -> Objects.equals(((Number) r.get("id")).longValue(), id))
        .findFirst()
        .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada"));
  }

  @Transactional
  public Map<String, Object> actualizarActaCita(Long id, String estado, String acuerdosActa) {
    String est =
        estado == null || estado.isBlank()
            ? "ATENDIDA"
            : estado.trim().toUpperCase(Locale.ROOT);
    int rows =
        jdbc.update(
            "UPDATE public.citas_entrevistas SET estado = ?, acuerdos_acta = ? WHERE id = ?",
            est,
            acuerdosActa != null && !acuerdosActa.isBlank() ? acuerdosActa.trim() : null,
            id);
    if (rows == 0) {
      throw new ResourceNotFoundException("Cita no encontrada: " + id);
    }
    Map<String, Object> item =
        listarCitas(null).stream()
            .filter(r -> Objects.equals(((Number) r.get("id")).longValue(), id))
            .findFirst()
            .orElse(Map.of("id", id, "estado", est));
    if (correoRapido != null && item.get("matriculaId") != null) {
      notificarApoderadosMatricula(
          ((Number) item.get("matriculaId")).longValue(),
          "Actualización de cita escolar — " + est,
          "<p>Su cita escolar ha sido actualizada a estado <strong>"
              + est
              + "</strong>.</p>"
              + (acuerdosActa != null && !acuerdosActa.isBlank()
                  ? "<p><strong>Acuerdos:</strong> " + acuerdosActa.trim() + "</p>"
                  : ""));
    }
    return item;
  }

  // ==================== 3. FICHA DE SALUD Y EMERGENCIAS ====================

  @Transactional(readOnly = true)
  public Map<String, Object> obtenerFichaSalud(Long estudianteId) {
    List<Map<String, Object>> list =
        jdbc.queryForList(
            """
            SELECT estudiante_id AS "estudianteId",
                   grupo_sanguineo AS "grupoSanguineo",
                   alergias,
                   medicamentos,
                   seguro_medico AS "seguroMedico",
                   contacto_emergencia_nombre AS "contactoEmergenciaNombre",
                   contacto_emergencia_telefono AS "contactoEmergenciaTelefono",
                   observaciones,
                   actualizado_en AS "actualizadoEn"
            FROM public.ficha_salud_estudiante
            WHERE estudiante_id = ?
            """,
            estudianteId);
    if (list.isEmpty()) {
      return Map.of("estudianteId", estudianteId);
    }
    return list.get(0);
  }

  @Transactional
  public Map<String, Object> guardarFichaSalud(Long estudianteId, Map<String, String> body) {
    jdbc.update(
        """
        INSERT INTO public.ficha_salud_estudiante
          (estudiante_id, grupo_sanguineo, alergias, medicamentos, seguro_medico,
           contacto_emergencia_nombre, contacto_emergencia_telefono, observaciones, actualizado_en)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW())
        ON CONFLICT (estudiante_id) DO UPDATE SET
          grupo_sanguineo = EXCLUDED.grupo_sanguineo,
          alergias = EXCLUDED.alergias,
          medicamentos = EXCLUDED.medicamentos,
          seguro_medico = EXCLUDED.seguro_medico,
          contacto_emergencia_nombre = EXCLUDED.contacto_emergencia_nombre,
          contacto_emergencia_telefono = EXCLUDED.contacto_emergencia_telefono,
          observaciones = EXCLUDED.observaciones,
          actualizado_en = NOW()
        """,
        estudianteId,
        opt(body.get("grupoSanguineo")),
        opt(body.get("alergias")),
        opt(body.get("medicamentos")),
        opt(body.get("seguroMedico")),
        opt(body.get("contactoEmergenciaNombre")),
        opt(body.get("contactoEmergenciaTelefono")),
        opt(body.get("observaciones")));
    return obtenerFichaSalud(estudianteId);
  }

  // ==================== 4. CALENDARIO ESCOLAR ====================

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listarCalendario(Short anioLectivoId) {
    String base =
        """
        SELECT id,
               anio_lectivo_id AS "anioLectivoId",
               titulo,
               tipo_evento AS "tipoEvento",
               fecha_inicio AS "fechaInicio",
               fecha_fin AS "fechaFin",
               descripcion
        FROM public.eventos_calendario_escolar
        """;
    String orden = " ORDER BY fecha_inicio ASC, id DESC LIMIT 120";
    if (anioLectivoId != null) {
      List<Map<String, Object>> delAnio = jdbc.queryForList(base + " WHERE anio_lectivo_id = ? " + orden, anioLectivoId);
      if (!delAnio.isEmpty()) {
        return delAnio;
      }
    }
    return jdbc.queryForList(base + orden);
  }

  @Transactional
  public Map<String, Object> crearEventoCalendario(
      Short anioLectivoId,
      String titulo,
      String tipoEvento,
      LocalDate fechaInicio,
      LocalDate fechaFin,
      String descripcion,
      Long actorId) {
    if (titulo == null || titulo.isBlank() || fechaInicio == null) {
      throw new BusinessException("El título y fecha de inicio del evento son obligatorios.");
    }
    Long id =
        jdbc.queryForObject(
            """
            INSERT INTO public.eventos_calendario_escolar
              (anio_lectivo_id, titulo, tipo_evento, fecha_inicio, fecha_fin, descripcion, creado_por, creado_en)
            VALUES (?, ?, ?, ?, ?, ?, ?, NOW())
            RETURNING id
            """,
            Long.class,
            anioLectivoId,
            titulo.trim(),
            tipoEvento == null || tipoEvento.isBlank()
                ? "ACADEMICO"
                : tipoEvento.trim().toUpperCase(Locale.ROOT),
            Date.valueOf(fechaInicio),
            fechaFin != null ? Date.valueOf(fechaFin) : null,
            opt(descripcion),
            actorId);
    return listarCalendario(anioLectivoId).stream()
        .filter(e -> Objects.equals(((Number) e.get("id")).longValue(), id))
        .findFirst()
        .orElse(Map.of("id", id, "titulo", titulo.trim()));
  }

  @Transactional
  public void eliminarEventoCalendario(Long id) {
    jdbc.update("DELETE FROM public.eventos_calendario_escolar WHERE id = ?", id);
  }

  // ==================== 5. PARÁMETROS INSTITUCIONALES & CUMPLIMIENTO ====================

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listarParametros() {
    return jdbc.queryForList(
        """
        SELECT clave, valor, descripcion, actualizado_en AS "actualizadoEn"
        FROM public.parametros_institucionales
        ORDER BY clave ASC
        """);
  }

  @Transactional
  public List<Map<String, Object>> actualizarParametros(Map<String, String> valores) {
    if (valores != null) {
      for (Map.Entry<String, String> e : valores.entrySet()) {
        if (e.getKey() != null && !e.getKey().isBlank() && e.getValue() != null) {
          jdbc.update(
              """
              INSERT INTO public.parametros_institucionales (clave, valor, actualizado_en)
              VALUES (?, ?, NOW())
              ON CONFLICT (clave) DO UPDATE SET valor = EXCLUDED.valor, actualizado_en = NOW()
              """,
              e.getKey().trim().toUpperCase(Locale.ROOT),
              e.getValue().trim());
        }
      }
    }
    return listarParametros();
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listarCumplimientoNotas(Short anioLectivoId) {
    String sql =
        """
        SELECT asignacion_docente_id AS "asignacionDocenteId",
               anio_lectivo_id AS "anioLectivoId",
               docente_id AS "docenteId",
               docente_nombre AS "docenteNombre",
               curso_nombre AS "cursoNombre",
               seccion_label AS "seccionLabel",
               total_calificaciones AS "totalCalificaciones"
        FROM public.v_cumplimiento_notas_docente
        """
            + (anioLectivoId != null ? " WHERE anio_lectivo_id = ? " : "")
            + " ORDER BY total_calificaciones ASC, docente_nombre ASC LIMIT 200";
    return anioLectivoId != null ? jdbc.queryForList(sql, anioLectivoId) : jdbc.queryForList(sql);
  }

  private void notificarApoderadosMatricula(Long matriculaId, String asunto, String html) {
    List<String> correos =
        jdbc.query(
            """
            SELECT DISTINCT COALESCE(NULLIF(TRIM(u.correo_electronico), ''), ap.correo_electronico) AS correo
            FROM public.matriculas m
            JOIN public.estudiante_apoderados ea ON ea.estudiante_id = m.estudiante_id
            JOIN public.apoderados ap ON ap.id = ea.apoderado_id
            LEFT JOIN public.usuarios u ON u.id = ap.usuario_id
            WHERE m.id = ?
            """,
            (rs, rowNum) -> rs.getString("correo"),
            matriculaId);
    correoRapido.enviarLoteParalelo(correos, asunto, html);
  }

  private String opt(String v) {
    if (v == null) return null;
    String t = v.trim();
    return t.isEmpty() ? null : t;
  }
}
