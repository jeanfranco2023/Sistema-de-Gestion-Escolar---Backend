package com.colegio.shuji.curriculo.application.dto.out;

import java.time.LocalDate;
import java.time.OffsetDateTime;

public record SuplenciaDocenteResponseDto(
    Long id,
    Long asignacionDocenteId,
    Short anioLectivoId,
    Integer seccionId,
    String seccionLabel,
    String cursoNombre,
    Long docenteTitularId,
    String docenteTitularNombre,
    Long docenteSuplenteId,
    String docenteSuplenteNombre,
    String tipoJustificacion,
    String motivo,
    LocalDate fechaInicio,
    LocalDate fechaFin,
    String estado,
    String documentoReferencia,
    String observacion,
    Long registradoPor,
    OffsetDateTime creadoEn
) {}
