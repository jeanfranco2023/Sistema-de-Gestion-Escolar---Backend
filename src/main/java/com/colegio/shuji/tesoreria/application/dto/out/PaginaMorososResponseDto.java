package com.colegio.shuji.tesoreria.application.dto.out;

import java.math.BigDecimal;
import java.util.List;

public record PaginaMorososResponseDto(
    List<MorosoResponseDto> items,
    int page,
    int size,
    long totalElements,
    int totalPages,
    BigDecimal deudaTotalGeneral) {}
