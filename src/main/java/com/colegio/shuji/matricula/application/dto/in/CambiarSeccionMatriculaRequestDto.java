package com.colegio.shuji.matricula.application.dto.in;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CambiarSeccionMatriculaRequestDto(
    @NotNull(message = "La sección destino es obligatoria")
    @Positive(message = "La sección destino debe ser válida")
    Integer seccionDestinoId,
    @NotBlank(message = "El motivo del cambio de sección es obligatorio")
    @Size(max = 300, message = "El motivo no puede superar los 300 caracteres")
    String motivo,
    @Size(max = 1000, message = "La observación no puede superar los 1000 caracteres")
    String observacion
) {}
