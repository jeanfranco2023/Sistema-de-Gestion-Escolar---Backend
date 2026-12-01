package com.colegio.shuji.asistencia.application.dto.out;

import java.time.OffsetDateTime;

public record SalidaEstudianteResponseDto(
    Long id,
    Long matriculaId,
    Long estudianteId,
    String estudianteNombre,
    String estudianteDni,
    String seccionLabel,
    String tipoSalida,
    OffsetDateTime fechaHoraSalida,
    String motivo,
    String personaRetiraNombre,
    String personaRetiraDni,
    String parentesco,
    String observacion,
    Long registradoPorUsuarioId,
    String registradoPorNombre
) {}
