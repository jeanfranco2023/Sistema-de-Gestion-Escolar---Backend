package com.colegio.shuji.tesoreria.infrastructure.controller.rest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tesoreria")
@RequiredArgsConstructor
@Tag(name = "Tesoreria")
public class ArqueoCajaController {

  private final JdbcTemplate jdbc;

  @GetMapping("/arqueo-diario")
  @PreAuthorize("hasAnyRole('DIRECCION','SECRETARIA','ADMINISTRADOR')")
  @Operation(summary = "Resumen de arqueo diario de caja agrupado por método de pago")
  public Map<String, Object> arqueoDiario(
      @RequestParam(name = "fecha", required = false) LocalDate fecha) {
    LocalDate dia = fecha != null ? fecha : LocalDate.now(ZoneId.of("America/Lima"));
    List<Map<String, Object>> detalle =
        jdbc.queryForList(
            """
            SELECT COALESCE(metodo_pago, 'OTRO') AS "metodoPago",
                   COUNT(1)::int AS cantidad,
                   COALESCE(SUM(monto_pagado), 0)::numeric(12,2) AS total
            FROM public.pagos_transacciones
            WHERE (fecha_pago AT TIME ZONE 'America/Lima')::date = ?
              AND estado_pago = 'APROBADO'
            GROUP BY COALESCE(metodo_pago, 'OTRO')
            ORDER BY total DESC
            """,
            Date.valueOf(dia));

    BigDecimal totalGeneral = BigDecimal.ZERO;
    int totalOperaciones = 0;
    for (Map<String, Object> row : detalle) {
      Object t = row.get("total");
      if (t instanceof BigDecimal bd) {
        totalGeneral = totalGeneral.add(bd);
      } else if (t instanceof Number n) {
        totalGeneral = totalGeneral.add(BigDecimal.valueOf(n.doubleValue()));
      }
      Object c = row.get("cantidad");
      if (c instanceof Number n) {
        totalOperaciones += n.intValue();
      }
    }

    Map<String, Object> res = new LinkedHashMap<>();
    res.put("fecha", dia.toString());
    res.put("totalGeneral", totalGeneral);
    res.put("totalOperaciones", totalOperaciones);
    res.put("porMetodo", detalle);
    return res;
  }
}
