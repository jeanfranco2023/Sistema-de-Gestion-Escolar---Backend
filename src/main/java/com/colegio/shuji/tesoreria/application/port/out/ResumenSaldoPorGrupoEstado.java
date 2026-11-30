package com.colegio.shuji.tesoreria.application.port.out;

import com.colegio.shuji.tesoreria.domain.enums.EstadoObligacion;
import java.math.BigDecimal;

/** Proyección de lectura para agrupar obligaciones por nivel, sección y concepto. */
public record ResumenSaldoPorGrupoEstado(
    Short anioLectivoId,
    Short nivelId,
    String nivel,
    Short gradoId,
    String grado,
    Integer seccionId,
    String letraSeccion,
    Short conceptoId,
    String concepto,
    EstadoObligacion estado,
    Long cantidadObligaciones,
    BigDecimal montoBase,
    BigDecimal montoMora,
    BigDecimal montoDescuento,
    BigDecimal recaudadoAcumulado,
    BigDecimal saldoPendiente) {}
