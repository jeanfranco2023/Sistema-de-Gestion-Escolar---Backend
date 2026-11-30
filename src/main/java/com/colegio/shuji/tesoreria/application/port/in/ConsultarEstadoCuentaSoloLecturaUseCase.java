package com.colegio.shuji.tesoreria.application.port.in;

import com.colegio.shuji.tesoreria.application.dto.out.EstadoCuentaEstudianteResponseDto;

public interface ConsultarEstadoCuentaSoloLecturaUseCase {
  EstadoCuentaEstudianteResponseDto consultarEstadoCuenta(Long estudianteId);
}