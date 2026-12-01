package com.colegio.shuji.matricula.infrastructure.service;

import com.colegio.shuji.academico.application.port.out.SeccionRepositoryPort;
import com.colegio.shuji.academico.domain.model.Seccion;
import com.colegio.shuji.matricula.application.dto.in.CambiarSeccionMatriculaRequestDto;
import com.colegio.shuji.matricula.application.dto.out.HistorialCambioSeccionResponseDto;
import com.colegio.shuji.matricula.application.dto.out.MatriculaResponseDto;
import com.colegio.shuji.matricula.application.mapper.MatriculaMapper;
import com.colegio.shuji.matricula.application.port.out.MatriculaRepositoryPort;
import com.colegio.shuji.matricula.domain.enums.EstadoMatricula;
import com.colegio.shuji.matricula.domain.model.Matricula;
import com.colegio.shuji.shared.application.port.out.AuditContextPort;
import com.colegio.shuji.shared.domain.exception.BusinessException;
import com.colegio.shuji.shared.domain.exception.ResourceNotFoundException;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CambioSeccionService {

  private final MatriculaRepositoryPort matriculas;
  private final SeccionRepositoryPort secciones;
  private final MatriculaMapper mapper;
  private final JdbcTemplate jdbcTemplate;
  private final AuditContextPort auditContext;

  @Transactional
  public MatriculaResponseDto cambiarSeccion(
      Long matriculaId, CambiarSeccionMatriculaRequestDto request, Long actorUsuarioId) {
    Matricula matricula =
        matriculas
            .bloquearPorId(matriculaId)
            .orElseThrow(() -> new ResourceNotFoundException("Matrícula no encontrada: " + matriculaId));

    if (matricula.getEstadoMatricula() != EstadoMatricula.MATRICULADO) {
      throw new BusinessException(
          "Solo se puede cambiar de sección a un estudiante con matrícula activa (MATRICULADO).");
    }

    Integer origenId = matricula.getSeccionId();
    Integer destinoId = request.seccionDestinoId();
    if (origenId == null) {
      throw new BusinessException("La matrícula no tiene sección de origen asignada.");
    }
    if (Objects.equals(origenId, destinoId)) {
      throw new BusinessException("La sección destino debe ser distinta a la sección actual.");
    }

    // Bloqueo determinístico por orden de ID para evitar deadlocks entre dos cambios simultáneos
    Integer primero = Math.min(origenId, destinoId);
    Integer segundo = Math.max(origenId, destinoId);
    Seccion sPrimero =
        secciones
            .bloquearPorId(primero)
            .orElseThrow(() -> new ResourceNotFoundException("Sección no encontrada: " + primero));
    Seccion sSegundo =
        secciones
            .bloquearPorId(segundo)
            .orElseThrow(() -> new ResourceNotFoundException("Sección no encontrada: " + segundo));

    Seccion origen = Objects.equals(sPrimero.getId(), origenId) ? sPrimero : sSegundo;
    Seccion destino = Objects.equals(sPrimero.getId(), destinoId) ? sPrimero : sSegundo;

    if (!Objects.equals(origen.getAnioLectivoId(), destino.getAnioLectivoId())) {
      throw new BusinessException("La sección destino pertenece a otro año lectivo.");
    }
    if (!Objects.equals(origen.getGradoId(), destino.getGradoId())) {
      throw new BusinessException(
          "El cambio interno de sección solo está permitido entre secciones del mismo grado.");
    }

    // El trigger trg_gestionar_vacante_matricula ajusta vacantes_ocupadas (origen -1, destino +1)
    // al cambiar seccion_id; ajustarlas tambien aqui las contaba dos veces.
    destino.verificarCupo();

    matricula.cambiarSeccion(destinoId);
    Matricula guardada = matriculas.guardar(matricula);

    if (actorUsuarioId != null) {
      auditContext.setCurrentUserId(actorUsuarioId);
    }

    jdbcTemplate.update(
        """
        INSERT INTO public.historial_cambios_seccion
          (matricula_id, estudiante_id, seccion_origen_id, seccion_destino_id, motivo, observacion, usuario_id, fecha_cambio)
        VALUES (?, ?, ?, ?, ?, ?, ?, NOW())
        """,
        matricula.getId(),
        matricula.getEstudianteId(),
        origenId,
        destinoId,
        request.motivo().trim(),
        request.observacion() == null || request.observacion().isBlank()
            ? null
            : request.observacion().trim(),
        actorUsuarioId);

    return mapper.toResponse(guardada);
  }

  @Transactional(readOnly = true)
  public List<HistorialCambioSeccionResponseDto> listarHistorial(Long matriculaId) {
    String sql =
        """
        SELECT h.id,
               h.matricula_id,
               h.estudiante_id,
               TRIM(COALESCE(e.apellido_paterno_estudiante,'') || ' ' || COALESCE(e.apellido_materno_estudiante,'') || ', ' || COALESCE(e.nombres_estudiante,'')) AS estudiante_nombre,
               e.numero_documento AS estudiante_dni,
               h.seccion_origen_id,
               TRIM(COALESCE(go.nombre_grado,'') || ' ' || COALESCE(so.letra,'')) AS seccion_origen_label,
               h.seccion_destino_id,
               TRIM(COALESCE(gd.nombre_grado,'') || ' ' || COALESCE(sd.letra,'')) AS seccion_destino_label,
               h.motivo,
               h.observacion,
               h.usuario_id,
               COALESCE(u.nombre_completo, u.nombre_usuario, 'Sistema') AS usuario_nombre,
               h.fecha_cambio
        FROM public.historial_cambios_seccion h
        LEFT JOIN public.estudiantes e ON e.id = h.estudiante_id
        LEFT JOIN public.secciones so ON so.id = h.seccion_origen_id
        LEFT JOIN public.grados go ON go.id = so.grado_id
        LEFT JOIN public.secciones sd ON sd.id = h.seccion_destino_id
        LEFT JOIN public.grados gd ON gd.id = sd.grado_id
        LEFT JOIN public.usuarios u ON u.id = h.usuario_id
        """
            + (matriculaId != null ? " WHERE h.matricula_id = ? " : "")
            + " ORDER BY h.fecha_cambio DESC, h.id DESC LIMIT 200";

    if (matriculaId != null) {
      return jdbcTemplate.query(sql, (rs, rowNum) -> mapRow(rs), matriculaId);
    }
    return jdbcTemplate.query(sql, (rs, rowNum) -> mapRow(rs));
  }

  private HistorialCambioSeccionResponseDto mapRow(java.sql.ResultSet rs) throws java.sql.SQLException {
    Timestamp ts = rs.getTimestamp("fecha_cambio");
    OffsetDateTime fecha = ts != null ? ts.toInstant().atOffset(ZoneOffset.UTC) : null;
    long userIdRaw = rs.getLong("usuario_id");
    Long userId = rs.wasNull() ? null : userIdRaw;
    return new HistorialCambioSeccionResponseDto(
        rs.getLong("id"),
        rs.getLong("matricula_id"),
        rs.getLong("estudiante_id"),
        rs.getString("estudiante_nombre"),
        rs.getString("estudiante_dni"),
        rs.getInt("seccion_origen_id"),
        rs.getString("seccion_origen_label"),
        rs.getInt("seccion_destino_id"),
        rs.getString("seccion_destino_label"),
        rs.getString("motivo"),
        rs.getString("observacion"),
        userId,
        rs.getString("usuario_nombre"),
        fecha);
  }
}
