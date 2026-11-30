package com.colegio.shuji.usuario.application.dto.in;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SolicitarRecuperacionRequestDto(
    @NotBlank(message = "Ingrese su usuario o correo electrónico")
    @Size(max = 100, message = "El identificador no debe exceder 100 caracteres")
    String identificador) {}
