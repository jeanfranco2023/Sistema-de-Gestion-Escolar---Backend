package com.colegio.shuji.tesoreria.application.dto.out;

import java.math.BigDecimal;
import java.util.List;

public record PaginaObligacionesVistaDto(
    List<ObligacionResponseDto> items,
    long totalRegistros,
    int page,
    int size,
    int totalPaginas,
    BigDecimal totalPagado,
    BigDecimal saldoPendiente,
    long cuotasDisponibles) {}
