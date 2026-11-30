package com.colegio.shuji.matricula.application.dto.out;

import java.time.OffsetDateTime;

public record HistorialCambioSeccionResponseDto(
    Long id,
    Long matriculaId,
    Long estudianteId,
    String estudianteNombre,
    String estudianteDni,
    Integer seccionOrigenId,
    String seccionOrigenLabel,
    Integer seccionDestinoId,
    String seccionDestinoLabel,
    String motivo,
    String observacion,
    Long usuarioId,
    String usuarioNombre,
    OffsetDateTime fechaCambio
) {}
