package com.colegio.shuji.tesoreria.application.dto.out;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MorosoResponseDto(
    Long estudianteId,
    Long matriculaId,
    String nombreEstudiante,
    String dniEstudiante,
    Integer anio,
    Short nivelId,
    String nivelNombre,
    Short gradoId,
    String gradoNombre,
    Integer seccionId,
    String seccionLetra,
    int cuotasVencidas,
    int diasAtrasoMaximo,
    BigDecimal montoBaseVencido,
    BigDecimal montoMora,
    BigDecimal saldoVencidoTotal,
    LocalDate vencimientoMasAntiguo) {}
