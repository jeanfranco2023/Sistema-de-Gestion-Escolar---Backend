package com.colegio.shuji.curriculo.application.dto.in;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record CrearSuplenciaDocenteRequestDto(
    @NotNull(message = "La asignación docente es obligatoria")
    @Positive(message = "La asignación docente debe ser válida")
    Long asignacionDocenteId,
    @NotNull(message = "El docente suplente es obligatorio")
    @Positive(message = "El docente suplente debe ser válido")
    Long docenteSuplenteId,
    @NotBlank(message = "El tipo de justificación es obligatorio")
    @Size(max = 40, message = "El tipo de justificación no puede superar los 40 caracteres")
    String tipoJustificacion,
    @NotBlank(message = "El motivo es obligatorio")
    @Size(max = 300, message = "El motivo no puede superar los 300 caracteres")
    String motivo,
    @NotNull(message = "La fecha de inicio es obligatoria")
    LocalDate fechaInicio,
    @NotNull(message = "La fecha de fin es obligatoria")
    LocalDate fechaFin,
    @Size(max = 200, message = "El documento de referencia no puede superar los 200 caracteres")
    String documentoReferencia,
    @Size(max = 1000, message = "La observación no puede superar los 1000 caracteres")
    String observacion
) {}
