package com.colegio.shuji.curriculo.application.service;

import com.colegio.shuji.curriculo.application.dto.in.CrearSuplenciaDocenteRequestDto;
import com.colegio.shuji.curriculo.application.dto.out.SuplenciaDocenteResponseDto;
import com.colegio.shuji.curriculo.application.port.out.AsignacionRepositoryPort;
import com.colegio.shuji.curriculo.domain.model.AsignacionDocente;
import com.colegio.shuji.shared.domain.exception.BusinessException;
import com.colegio.shuji.shared.domain.exception.ResourceNotFoundException;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SuplenciaDocenteService {

  private static final Set<String> TIPOS_JUSTIFICACION_VALIDOS =
      Set.of("MEDICO", "LICENCIA", "COMISION", "PERSONAL", "OTRO");
  private static final Set<String> ESTADOS_CIERRE_VALIDOS =
      Set.of("ACTIVA", "PROGRAMADA", "FINALIZADA", "CANCELADA");

  private final AsignacionRepositoryPort asignaciones;
  private final JdbcTemplate jdbcTemplate;

  @Transactional(readOnly = true)
  public List<SuplenciaDocenteResponseDto> listar(Short anioLectivoId, String estado) {
    StringBuilder sql =
        new StringBuilder(
            """
            SELECT id,
                   asignacion_docente_id,
                   anio_lectivo_id,
                   seccion_id,
                   seccion_label,
                   curso_nombre,
                   docente_titular_id,
                   docente_titular_nombre,
                   docente_suplente_id,
                   docente_suplente_nombre,
                   tipo_justificacion,
                   motivo,
                   fecha_inicio,
                   fecha_fin,
                   estado,
                   documento_referencia,
                   observacion,
                   registrado_por,
                   creado_en
            FROM public.v_suplencias_docentes_detalle
            WHERE 1 = 1
            """);

    java.util.List<Object> params = new java.util.ArrayList<>();
    if (anioLectivoId != null) {
      sql.append(" AND anio_lectivo_id = ? ");
      params.add(anioLectivoId);
    }
    if (estado != null && !estado.isBlank()) {
      sql.append(" AND estado = ? ");
      params.add(estado.trim().toUpperCase(Locale.ROOT));
    }
    sql.append(" ORDER BY fecha_inicio DESC, id DESC LIMIT 200 ");

    return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> mapRow(rs), params.toArray());
  }

  @Transactional
  public SuplenciaDocenteResponseDto registrar(
      CrearSuplenciaDocenteRequestDto request, Long actorUsuarioId) {
    if (request.fechaFin().isBefore(request.fechaInicio())) {
      throw new BusinessException(
          "La fecha de fin de la suplencia no puede ser anterior a la fecha de inicio.");
    }

    String tipoNorm = request.tipoJustificacion().trim().toUpperCase(Locale.ROOT);
    if (!TIPOS_JUSTIFICACION_VALIDOS.contains(tipoNorm)) {
      throw new BusinessException(
          "Tipo de justificación inválido. Use MEDICO, LICENCIA, COMISION, PERSONAL u OTRO.");
    }

    AsignacionDocente asignacion =
        asignaciones
            .buscarPorId(request.asignacionDocenteId())
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        "Asignación docente no encontrada: " + request.asignacionDocenteId()));

    if (Objects.equals(asignacion.getDocenteUsuarioId(), request.docenteSuplenteId())) {
      throw new BusinessException(
          "El docente suplente debe ser distinto al docente titular de la asignación.");
    }

    Integer esDocenteActivo =
        jdbcTemplate.queryForObject(
            """
            SELECT COUNT(1)
            FROM public.usuarios u
            JOIN public.usuario_roles ur ON ur.usuario_id = u.id
            JOIN public.roles r ON r.id = ur.rol_id
            WHERE u.id = ?
              AND COALESCE(u.activo, true) = true
              AND UPPER(REPLACE(r.codigo, 'ROL_', '')) = 'DOCENTE'
            """,
            Integer.class,
            request.docenteSuplenteId());

    if (esDocenteActivo == null || esDocenteActivo == 0) {
      throw new BusinessException(
          "El usuario elegido como suplente no tiene el rol DOCENTE activo.");
    }

    Integer solapadas =
        jdbcTemplate.queryForObject(
            """
            SELECT COUNT(1)
            FROM public.suplencias_docentes
            WHERE asignacion_docente_id = ?
              AND estado IN ('ACTIVA', 'PROGRAMADA')
              AND NOT (fecha_fin < ? OR fecha_inicio > ?)
            """,
            Integer.class,
            asignacion.getId(),
            Date.valueOf(request.fechaInicio()),
            Date.valueOf(request.fechaFin()));

    if (solapadas != null && solapadas > 0) {
      throw new BusinessException(
          "Ya existe una suplencia activa o programada que se cruza con esas fechas para esta asignación.");
    }

    LocalDate hoy = LocalDate.now();
    String estadoInicial = request.fechaInicio().isAfter(hoy) ? "PROGRAMADA" : "ACTIVA";

    Long nuevoId =
        jdbcTemplate.queryForObject(
            """
            INSERT INTO public.suplencias_docentes
              (asignacion_docente_id, docente_titular_id, docente_suplente_id,
               tipo_justificacion, motivo, fecha_inicio, fecha_fin, estado,
               documento_referencia, observacion, registrado_por, creado_en)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW())
            RETURNING id
            """,
            Long.class,
            asignacion.getId(),
            asignacion.getDocenteUsuarioId(),
            request.docenteSuplenteId(),
            tipoNorm,
            request.motivo().trim(),
            Date.valueOf(request.fechaInicio()),
            Date.valueOf(request.fechaFin()),
            estadoInicial,
            normalizarOpcional(request.documentoReferencia()),
            normalizarOpcional(request.observacion()),
            actorUsuarioId);

    return listar(null, null).stream()
        .filter(s -> Objects.equals(s.id(), nuevoId))
        .findFirst()
        .orElseThrow(() -> new ResourceNotFoundException("No se pudo recuperar la suplencia creada."));
  }

  @Transactional
  public SuplenciaDocenteResponseDto cambiarEstado(Long suplenciaId, String nuevoEstado) {
    String estadoNorm =
        nuevoEstado == null ? "" : nuevoEstado.trim().toUpperCase(Locale.ROOT);
    if (!ESTADOS_CIERRE_VALIDOS.contains(estadoNorm)) {
      throw new BusinessException(
          "Estado de suplencia inválido. Permitidos: ACTIVA, PROGRAMADA, FINALIZADA, CANCELADA.");
    }
    int actualizadas =
        jdbcTemplate.update(
            "UPDATE public.suplencias_docentes SET estado = ? WHERE id = ?",
            estadoNorm,
            suplenciaId);
    if (actualizadas == 0) {
      throw new ResourceNotFoundException("Suplencia docente no encontrada: " + suplenciaId);
    }
    return listar(null, null).stream()
        .filter(s -> Objects.equals(s.id(), suplenciaId))
        .findFirst()
        .orElseThrow(() -> new ResourceNotFoundException("Suplencia docente no encontrada: " + suplenciaId));
  }

  private String normalizarOpcional(String valor) {
    if (valor == null) return null;
    String limpio = valor.trim();
    return limpio.isEmpty() ? null : limpio;
  }

  private SuplenciaDocenteResponseDto mapRow(java.sql.ResultSet rs) throws java.sql.SQLException {
    Date fi = rs.getDate("fecha_inicio");
    Date ff = rs.getDate("fecha_fin");
    Timestamp ts = rs.getTimestamp("creado_en");
    OffsetDateTime creado = ts != null ? ts.toInstant().atOffset(ZoneOffset.UTC) : null;
    long regRaw = rs.getLong("registrado_por");
    Long regPor = rs.wasNull() ? null : regRaw;
    return new SuplenciaDocenteResponseDto(
        rs.getLong("id"),
        rs.getLong("asignacion_docente_id"),
        rs.getShort("anio_lectivo_id"),
        rs.getInt("seccion_id"),
        rs.getString("seccion_label"),
        rs.getString("curso_nombre"),
        rs.getLong("docente_titular_id"),
        rs.getString("docente_titular_nombre"),
        rs.getLong("docente_suplente_id"),
        rs.getString("docente_suplente_nombre"),
        rs.getString("tipo_justificacion"),
        rs.getString("motivo"),
        fi != null ? fi.toLocalDate() : null,
        ff != null ? ff.toLocalDate() : null,
        rs.getString("estado"),
        rs.getString("documento_referencia"),
        rs.getString("observacion"),
        regPor,
        creado);
  }
}
