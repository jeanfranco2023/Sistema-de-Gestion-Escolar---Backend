package com.colegio.shuji.tesoreria.infrastructure.adapter;

import com.colegio.shuji.tesoreria.application.dto.out.ObligacionResponseDto;
import com.colegio.shuji.tesoreria.application.dto.out.PaginaObligacionesVistaDto;
import com.colegio.shuji.tesoreria.domain.enums.EstadoObligacion;
import com.colegio.shuji.tesoreria.domain.enums.TipoConcepto;
import java.math.BigDecimal;
import java.sql.Date;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consulta paginada y KPIs agregados sobre la vista SQL v_tesoreria_obligaciones_detalle.
 */
@Component
@Transactional(readOnly = true)
public class TesoreriaVistaJdbcAdapter {

  private final NamedParameterJdbcTemplate jdbc;

  public TesoreriaVistaJdbcAdapter(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public PaginaObligacionesVistaDto listarPaginado(
      String q,
      Short anioLectivoId,
      Short nivelId,
      Short gradoId,
      Integer seccionId,
      String estado,
      Long matriculaId,
      boolean soloExtraordinarios,
      int page,
      int size) {
    int safePage = Math.max(0, page);
    int safeSize = Math.max(1, Math.min(size, 100));

    var params = new MapSqlParameterSource();
    var where = new StringBuilder(" WHERE 1=1 ");

    if (matriculaId != null && matriculaId > 0) {
      where.append(" AND v.matricula_id = :matriculaId ");
      params.addValue("matriculaId", matriculaId);
    }
    if (anioLectivoId != null && anioLectivoId > 0) {
      where.append(" AND v.anio_lectivo_id = :anioLectivoId ");
      params.addValue("anioLectivoId", anioLectivoId);
    }
    if (nivelId != null && nivelId > 0) {
      where.append(" AND v.nivel_id = :nivelId ");
      params.addValue("nivelId", nivelId);
    }
    if (gradoId != null && gradoId > 0) {
      where.append(" AND v.grado_id = :gradoId ");
      params.addValue("gradoId", gradoId);
    }
    if (seccionId != null && seccionId > 0) {
      where.append(" AND v.seccion_id = :seccionId ");
      params.addValue("seccionId", seccionId);
    }
    if (estado != null && !estado.isBlank()) {
      where.append(" AND v.estado = :estado ");
      params.addValue("estado", estado.trim());
    }
    if (soloExtraordinarios) {
      where.append(" AND v.tipo_concepto IN ('CERTIFICADO', 'OTRO') ");
    }
    if (q != null && !q.isBlank()) {
      where.append(
          " AND (v.nombre_estudiante ILIKE :q OR v.dni_estudiante ILIKE :q OR v.descripcion ILIKE :q) ");
      params.addValue("q", "%" + q.trim() + "%");
    }

    String aggSql =
        """
        SELECT
          COUNT(*) AS total_registros,
          COALESCE(SUM(v.total_pagado), 0) AS sum_pagado,
          COALESCE(SUM(CASE WHEN v.estado <> 'CANCELADO_POR_TRASLADO' THEN v.saldo_pendiente ELSE 0 END), 0) AS sum_saldo,
          COUNT(*) FILTER (WHERE v.saldo_pendiente > 0 AND v.estado <> 'CANCELADO_POR_TRASLADO') AS cuotas_disp
        FROM public.v_tesoreria_obligaciones_detalle v
        """
            + where;

    var stats =
        jdbc.queryForObject(
            aggSql,
            params,
            (rs, rowNum) ->
                new Object[] {
                  rs.getLong("total_registros"),
                  rs.getBigDecimal("sum_pagado"),
                  rs.getBigDecimal("sum_saldo"),
                  rs.getLong("cuotas_disp")
                });

    long totalRegistros = stats != null ? (Long) stats[0] : 0L;
    BigDecimal totalPagado =
        stats != null && stats[1] != null ? (BigDecimal) stats[1] : BigDecimal.ZERO;
    BigDecimal saldoPendiente =
        stats != null && stats[2] != null ? (BigDecimal) stats[2] : BigDecimal.ZERO;
    long cuotasDisponibles = stats != null ? (Long) stats[3] : 0L;
    int totalPaginas = totalRegistros == 0 ? 1 : (int) Math.ceil((double) totalRegistros / safeSize);

    params.addValue("limit", safeSize);
    params.addValue("offset", (long) safePage * safeSize);

    String pageSql =
        """
        SELECT
          v.id,
          v.matricula_id,
          v.concepto_id,
          v.tipo_concepto,
          v.numero_cuota,
          v.descripcion,
          v.fecha_vencimiento,
          v.monto_base,
          v.monto_mora,
          v.monto_descuento,
          v.total_pagado,
          v.saldo_pendiente,
          v.estado,
          v.nombre_estudiante
        FROM public.v_tesoreria_obligaciones_detalle v
        """
            + where
            + " ORDER BY v.fecha_vencimiento DESC, v.id DESC LIMIT :limit OFFSET :offset";

    List<ObligacionResponseDto> items =
        jdbc.query(
            pageSql,
            params,
            (rs, rowNum) -> {
              Date fv = rs.getDate("fecha_vencimiento");
              return new ObligacionResponseDto(
                  rs.getLong("id"),
                  rs.getLong("matricula_id"),
                  rs.getShort("concepto_id"),
                  TipoConcepto.valueOf(rs.getString("tipo_concepto")),
                  rs.getShort("numero_cuota"),
                  rs.getString("descripcion"),
                  fv != null ? fv.toLocalDate() : null,
                  rs.getBigDecimal("monto_base"),
                  rs.getBigDecimal("monto_mora"),
                  rs.getBigDecimal("monto_descuento"),
                  rs.getBigDecimal("total_pagado"),
                  rs.getBigDecimal("saldo_pendiente"),
                  EstadoObligacion.valueOf(rs.getString("estado")),
                  rs.getString("nombre_estudiante"));
            });

    return new PaginaObligacionesVistaDto(
        items,
        totalRegistros,
        safePage,
        safeSize,
        totalPaginas,
        totalPagado,
        saldoPendiente,
        cuotasDisponibles);
  }
}
