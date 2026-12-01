package com.colegio.shuji.asistencia.application.service;

import com.colegio.shuji.asistencia.application.dto.in.RegistrarSalidaEstudianteRequestDto;
import com.colegio.shuji.asistencia.application.dto.out.SalidaEstudianteResponseDto;
import com.colegio.shuji.shared.application.port.out.AuditContextPort;
import com.colegio.shuji.shared.domain.exception.BusinessException;
import com.colegio.shuji.shared.domain.exception.ResourceNotFoundException;
import com.colegio.shuji.shared.infrastructure.mail.NotificacionCorreoRapidoService;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SalidaEstudianteService {

  private static final Set<String> TIPOS_VALIDOS = Set.of("ANTICIPADA", "EXTRACURRICULAR");

  private final JdbcTemplate jdbcTemplate;
  private NotificacionCorreoRapidoService correoRapido;

  @Autowired
  public SalidaEstudianteService(
      JdbcTemplate jdbcTemplate,
      @Autowired(required = false) NotificacionCorreoRapidoService correoRapido) {
    this.jdbcTemplate = jdbcTemplate;
    this.correoRapido = correoRapido;
  }

  public SalidaEstudianteService(JdbcTemplate jdbcTemplate) {
    this(jdbcTemplate, null);
  }

  @Transactional(readOnly = true)
  public List<SalidaEstudianteResponseDto> listar(
      LocalDate fecha, String tipoSalida, Long matriculaId) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT id,
                   matricula_id,
                   estudiante_id,
                   estudiante_nombre,
                   estudiante_dni,
                   seccion_label,
                   tipo_salida,
                   fecha_hora_salida,
                   motivo,
                   persona_retira_nombre,
                   persona_retira_dni,
                   parentesco,
                   observacion,
                   registrado_por_usuario_id,
                   registrado_por_nombre
            FROM public.v_salidas_estudiantes_detalle
            WHERE 1 = 1
            """);

    List<Object> params = new ArrayList<>();
    if (fecha != null) {
      sql.append(" AND fecha_lima = ? ");
      params.add(java.sql.Date.valueOf(fecha));
    }
    if (tipoSalida != null && !tipoSalida.isBlank()) {
      sql.append(" AND tipo_salida = ? ");
      params.add(tipoSalida.trim().toUpperCase(Locale.ROOT));
    }
    if (matriculaId != null) {
      sql.append(" AND matricula_id = ? ");
      params.add(matriculaId);
    }
    sql.append(" ORDER BY fecha_hora_salida DESC, id DESC LIMIT 200 ");

    return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> mapRow(rs), params.toArray());
  }

  @Transactional(readOnly = true)
  public List<java.util.Map<String, Object>> listarAutorizadosRecojo(Long matriculaId) {
    return jdbcTemplate.queryForList(
        """
        SELECT matricula_id AS "matriculaId",
               estudiante_id AS "estudianteId",
               nombre_completo AS "nombreCompleto",
               dni,
               parentesco,
               tipo_autorizado AS "tipoAutorizado",
               permite_recojo AS "permiteRecojo"
        FROM public.v_autorizados_recojo_estudiante
        WHERE matricula_id = ?
        ORDER BY tipo_autorizado ASC, nombre_completo ASC
        """,
        matriculaId);
  }

  @Transactional
  public SalidaEstudianteResponseDto registrar(
      RegistrarSalidaEstudianteRequestDto request, Long actorUsuarioId) {
    String tipoNorm = request.tipoSalida().trim().toUpperCase(Locale.ROOT);
    if (!TIPOS_VALIDOS.contains(tipoNorm)) {
      throw new BusinessException(
          "Tipo de salida inválido. Use ANTICIPADA o EXTRACURRICULAR.");
    }

    List<Long> estIds =
        jdbcTemplate.query(
            "SELECT estudiante_id FROM public.matriculas WHERE id = ? AND estado_matricula = 'MATRICULADO'",
            (rs, rowNum) -> rs.getLong("estudiante_id"),
            request.matriculaId());

    if (estIds.isEmpty()) {
      throw new BusinessException(
          "La matrícula seleccionada no existe o no se encuentra en estado MATRICULADO.");
    }
    Long estudianteId = estIds.get(0);

    Long salidaId =
        jdbcTemplate.queryForObject(
            """
            INSERT INTO public.salidas_estudiantes
              (matricula_id, estudiante_id, tipo_salida, fecha_hora_salida, motivo,
               persona_retira_nombre, persona_retira_dni, parentesco, observacion,
               registrado_por_usuario_id, creado_en)
            VALUES (?, ?, ?, NOW(), ?, ?, ?, ?, ?, ?, NOW())
            RETURNING id
            """,
            Long.class,
            request.matriculaId(),
            estudianteId,
            tipoNorm,
            request.motivo().trim(),
            request.personaRetiraNombre().trim(),
            normalizar(request.personaRetiraDni()),
            normalizar(request.parentesco()),
            normalizar(request.observacion()),
            actorUsuarioId);

    SalidaEstudianteResponseDto creada =
        listar(null, null, request.matriculaId()).stream()
            .filter(s -> Objects.equals(s.id(), salidaId))
            .findFirst()
            .orElseThrow(
                () -> new ResourceNotFoundException("No se pudo recuperar la salida registrada."));

    if (correoRapido != null) {
      List<String> correosApoderados =
          jdbcTemplate.query(
              """
              SELECT DISTINCT COALESCE(NULLIF(TRIM(u.correo_electronico), ''), ap.correo_electronico) AS correo
              FROM public.estudiante_apoderados ea
              JOIN public.apoderados ap ON ap.id = ea.apoderado_id
              LEFT JOIN public.usuarios u ON u.id = ap.usuario_id
              WHERE ea.estudiante_id = ?
              """,
              (rs, rowNum) -> rs.getString("correo"),
              estudianteId);
      String asunto = "Aviso de salida " + tipoNorm.toLowerCase(Locale.ROOT) + " — " + creada.estudianteNombre();
      String html =
          "<p>Estimado padre/apoderado,</p>"
              + "<p>Se ha registrado una salida <strong>"
              + tipoNorm
              + "</strong> del estudiante <strong>"
              + creada.estudianteNombre()
              + "</strong> ("
              + creada.seccionLabel()
              + ").</p>"
              + "<ul><li><strong>Retirado por:</strong> "
              + creada.personaRetiraNombre()
              + "</li><li><strong>Motivo:</strong> "
              + creada.motivo()
              + "</li><li><strong>Registrado por:</strong> "
              + creada.registradoPorNombre()
              + "</li></ul>";
      correoRapido.enviarLoteParalelo(correosApoderados, asunto, html);
    }

    return creada;
  }

  private String normalizar(String val) {
    if (val == null) return null;
    String limpio = val.trim();
    return limpio.isEmpty() ? null : limpio;
  }

  private SalidaEstudianteResponseDto mapRow(java.sql.ResultSet rs) throws java.sql.SQLException {
    Timestamp ts = rs.getTimestamp("fecha_hora_salida");
    OffsetDateTime fechaHora = ts != null ? ts.toInstant().atOffset(ZoneOffset.UTC) : null;
    long regRaw = rs.getLong("registrado_por_usuario_id");
    Long regId = rs.wasNull() ? null : regRaw;
    return new SalidaEstudianteResponseDto(
        rs.getLong("id"),
        rs.getLong("matricula_id"),
        rs.getLong("estudiante_id"),
        rs.getString("estudiante_nombre"),
        rs.getString("estudiante_dni"),
        rs.getString("seccion_label"),
        rs.getString("tipo_salida"),
        fechaHora,
        rs.getString("motivo"),
        rs.getString("persona_retira_nombre"),
        rs.getString("persona_retira_dni"),
        rs.getString("parentesco"),
        rs.getString("observacion"),
        regId,
        rs.getString("registrado_por_nombre"));
  }
}
