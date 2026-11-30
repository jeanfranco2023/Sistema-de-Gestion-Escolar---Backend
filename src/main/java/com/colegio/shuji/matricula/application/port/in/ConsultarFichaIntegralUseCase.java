package com.colegio.shuji.matricula.application.port.in;

import com.colegio.shuji.matricula.application.dto.out.FichaIntegralResponseDto;

public interface ConsultarFichaIntegralUseCase {
  FichaIntegralResponseDto consultar(Long estudianteId);
}