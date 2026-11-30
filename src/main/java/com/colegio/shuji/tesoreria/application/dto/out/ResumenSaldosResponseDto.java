package com.colegio.shuji.tesoreria.application.dto.out;

import java.math.BigDecimal;
import java.util.List;

public record ResumenSaldosResponseDto(
    Short anioLectivoId,
    Short nivelId,
    Integer seccionId,
    long cantidadObligaciones,
    BigDecimal montoBase,
    BigDecimal montoMora,
    BigDecimal montoDescuento,
    BigDecimal recaudadoAcumulado,
    BigDecimal saldoPendiente,
    List<SaldoAgrupadoResponseDto> grupos) {}