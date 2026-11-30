package com.colegio.shuji.asistencia.application.dto.in;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record RegistrarSalidaEstudianteRequestDto(
    @NotNull(message = "La matrícula del estudiante es obligatoria")
    @Positive(message = "La matrícula debe ser válida")
    Long matriculaId,
    @NotBlank(message = "El tipo de salida es obligatorio")
    @Size(max = 30, message = "El tipo de salida no puede superar los 30 caracteres")
    String tipoSalida,
    @NotBlank(message = "El motivo de la salida es obligatorio")
    @Size(max = 300, message = "El motivo no puede superar los 300 caracteres")
    String motivo,
    @NotBlank(message = "El nombre de la persona que retira al estudiante es obligatorio")
    @Size(max = 160, message = "El nombre no puede superar los 160 caracteres")
    String personaRetiraNombre,
    @Size(max = 12, message = "El DNI no puede superar los 12 caracteres")
    String personaRetiraDni,
    @Size(max = 60, message = "El parentesco no puede superar los 60 caracteres")
    String parentesco,
    @Size(max = 1000, message = "La observación no puede superar los 1000 caracteres")
    String observacion
) {}
