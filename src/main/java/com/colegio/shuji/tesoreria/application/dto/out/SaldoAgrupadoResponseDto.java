package com.colegio.shuji.tesoreria.application.dto.out;

import java.math.BigDecimal;

public record SaldoAgrupadoResponseDto(
    Short anioLectivoId,
    Short nivelId,
    String nivel,
    Short gradoId,
    String grado,
    Integer seccionId,
    String seccion,
    Short conceptoId,
    String concepto,
    long cantidadObligaciones,
    BigDecimal montoBase,
    BigDecimal montoMora,
    BigDecimal montoDescuento,
    BigDecimal recaudadoAcumulado,
    BigDecimal saldoPendiente) {}